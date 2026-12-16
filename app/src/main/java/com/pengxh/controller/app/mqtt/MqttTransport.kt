package com.pengxh.controller.app.mqtt

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.util.Log
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.pengxh.controller.app.extensions.hexToBytes
import com.pengxh.controller.app.mqtt.codec.ChunkAssembler
import com.pengxh.controller.app.mqtt.codec.MqttCipher
import com.pengxh.controller.app.mqtt.codec.MqttCounterStore
import com.pengxh.controller.app.mqtt.codec.MqttFrame
import com.pengxh.controller.app.utils.AppConfig
import com.pengxh.controller.app.utils.Constant
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.eclipse.paho.client.mqttv3.IMqttDeliveryToken
import org.eclipse.paho.client.mqttv3.MqttAsyncClient
import org.eclipse.paho.client.mqttv3.MqttCallbackExtended
import org.eclipse.paho.client.mqttv3.MqttConnectOptions
import org.eclipse.paho.client.mqttv3.MqttMessage
import org.eclipse.paho.client.mqttv3.persist.MqttDefaultFilePersistence
import java.security.SecureRandom
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * MQTT 传输层：连接、订阅、收发密文帧；业务解析交给上层。
 */
object MqttTransport {

    private val kTag = "MqttTransport"
    private const val CONNECT_TIMEOUT_MS = 10_000L
    private const val DEBOUNCE_MILLIS = 3_000L

    // 断线重连退避，单位秒
    private val BACKOFF_SECONDS = intArrayOf(1, 2, 4, 8, 16, 30)

    interface TransportListener {
        fun onConnected()
        fun onMessage(json: JsonObject)
        fun onImage(msgId: String, bytes: ByteArray)
        fun onConnectionLost()
    }

    private val exceptionHandler = CoroutineExceptionHandler { _, e ->
        Log.e(kTag, "coroutine failed", e)
    }

    // 单例生命周期跟随进程
    private val scope =
        CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate + exceptionHandler)

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            // 网络恢复立即重连，3 秒防抖合并连续回调
            requestReconnect()
        }
    }

    private fun requestReconnect() {
        if (!started || connecting) return
        val now = System.currentTimeMillis()
        if (now - lastReconnectRequestAt < DEBOUNCE_MILLIS) return
        lastReconnectRequestAt = now
        reconnectJob?.cancel()
        reconnectJob = scope.launch {
            delay(DEBOUNCE_MILLIS)
            appContext?.let { connect(it) }
        }
    }

    @Volatile
    private var connecting = false

    @Volatile
    private var started = false
    private var failureCount = 0
    private var lastReconnectRequestAt = 0L
    private var reconnectJob: Job? = null
    private var networkCallbackRegistered = false

    private var appContext: Context? = null
    private var listener: TransportListener? = null
    private var client: MqttAsyncClient? = null
    private var cipher: MqttCipher? = null
    private val assembler = ChunkAssembler()
    private var roomId = ""
    private var ctlId = ""

    fun start(context: Context, listener: TransportListener) {
        val app = context.applicationContext
        this.appContext = app
        this.listener = listener
        this.started = true

        val newRoomId = AppConfig.loadString(Constant.MQTT_ROOM_ID_KEY)
        if (client != null && newRoomId != roomId) {
            Log.d(kTag, "配对凭据已变更，断开旧连接 $roomId")
            destroyClient()
        }
        roomId = newRoomId
        val psk = AppConfig.loadString(Constant.MQTT_PSK_KEY)
        if (roomId.isEmpty() || psk.isEmpty()) {
            Log.w(kTag, "配对凭据缺失，跳过连接")
            return
        }

        ctlId = ensureCtlId()
        cipher = MqttCipher(psk.hexToBytes(), roomId, MqttCounterStore())

        val cm = app.getSystemService(ConnectivityManager::class.java)
        if (cm != null && !networkCallbackRegistered) {
            cm.registerDefaultNetworkCallback(networkCallback)
            networkCallbackRegistered = true
        }
        connect(app)
    }

    private fun ensureCtlId(): String {
        var id = AppConfig.loadString(Constant.MQTT_CTL_ID_KEY)
        if (id.isEmpty()) {
            val bytes = ByteArray(8).also { SecureRandom().nextBytes(it) }
            id = bytes.joinToString("") { "%02x".format(it) }
            AppConfig.saveString(Constant.MQTT_CTL_ID_KEY, id)
        }
        return id
    }

    private fun connect(context: Context) {
        if (!started || connecting) return
        if (client?.isConnected == true) return
        if (cipher == null) return
        if (!hasNetwork()) {
            Log.w(kTag, "无可用网络，等待网络恢复后重连")
            return
        }
        connecting = true
        scope.launch {
            withContext(Dispatchers.IO) {
                try {
                    val broker = AppConfig.loadString(Constant.MQTT_BROKER_KEY)
                    val c = MqttAsyncClient(
                        broker,
                        "tc-$ctlId",
                        MqttDefaultFilePersistence(context.filesDir.absolutePath)
                    )
                    c.setCallback(callback)
                    val options = MqttConnectOptions().apply {
                        isCleanSession = false
                        keepAliveInterval = 60
                        connectionTimeout = 20
                        val user = AppConfig.loadString(Constant.MQTT_USERNAME_KEY)
                        if (user.isNotEmpty()) {
                            userName = user
                            password = AppConfig.loadString(Constant.MQTT_PASSWORD_KEY)
                                .toCharArray()
                        }
                    }
                    c.connect(options).waitForCompletion(CONNECT_TIMEOUT_MS)
                    client = c
                } catch (e: Exception) {
                    connecting = false
                    failureCount++
                    Log.e(kTag, "连接失败，第 $failureCount 次", e)
                    scheduleBackoffReconnect()
                }
            }
        }
    }

    private fun hasNetwork(): Boolean {
        val ctx = appContext ?: return false
        val cm = ctx.getSystemService(ConnectivityManager::class.java) ?: return false
        val network = cm.activeNetwork ?: return false
        val capabilities = cm.getNetworkCapabilities(network) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private val callback = object : MqttCallbackExtended {
        override fun connectComplete(reconnect: Boolean, serverURI: String?) {
            connecting = false
            failureCount = 0
            reconnectJob?.cancel()
            Log.d(kTag, "连接成功 $serverURI (reconnect=$reconnect)")
            scope.launch {
                val c = client ?: return@launch
                withContext(Dispatchers.IO) {
                    try {
                        c.subscribe("dt/$roomId/up", 1)
                        c.subscribe("dt/$roomId/state", 1)
                    } catch (e: Exception) {
                        Log.e(kTag, "订阅失败", e)
                    }
                }
                listener?.onConnected()
            }
        }

        override fun messageArrived(topic: String, message: MqttMessage) {
            val frame = cipher?.open(message.payload, Direction.UP) ?: return
            when (frame) {
                is MqttFrame.Message -> {
                    val json = runCatching {
                        JsonParser.parseString(frame.json).asJsonObject
                    }.getOrNull() ?: return
                    scope.launch {
                        listener?.onMessage(json)
                    }
                }

                is MqttFrame.Chunk -> {
                    val full = assembler.feed(frame) ?: return
                    val msgId = frame.msgId.joinToString("") { "%02x".format(it) }
                    scope.launch {
                        listener?.onImage(msgId, full)
                    }
                }
            }
        }

        override fun connectionLost(cause: Throwable?) {
            scope.launch {
                listener?.onConnectionLost()
            }
            scheduleBackoffReconnect()
        }

        override fun deliveryComplete(token: IMqttDeliveryToken?) {

        }
    }

    private fun scheduleBackoffReconnect() {
        if (!started) return
        reconnectJob?.cancel()
        reconnectJob = scope.launch {
            val base = BACKOFF_SECONDS[failureCount.coerceAtMost(BACKOFF_SECONDS.lastIndex)]
            // ±20% 抖动，避免两端同频重连
            val jitter = (base * 1000 * Random.nextDouble(-0.2, 0.2)).roundToInt()
            val delayMillis = (base * 1000 + jitter).coerceAtLeast(500)
            Log.d(kTag, "${delayMillis}ms 后重连（第 $failureCount 次失败）")
            delay(delayMillis.toLong())
            appContext?.let {
                connect(it)
            }
        }
    }

    // 下发指令信封明文：seal 用 DOWN，发到 dt/{roomId}/down
    suspend fun publish(json: String): Boolean = withContext(Dispatchers.IO) {
        val c = client ?: return@withContext false
        val cp = cipher ?: return@withContext false
        try {
            val envelope = cp.seal(json.toByteArray(Charsets.UTF_8), Direction.DOWN)
            c.publish(
                "dt/$roomId/down",
                MqttMessage(envelope).apply { qos = 1 }
            ).waitForCompletion(CONNECT_TIMEOUT_MS)
            true
        } catch (e: Exception) {
            Log.e(kTag, "下发失败", e)
            false
        }
    }

    fun stop() {
        started = false
        reconnectJob?.cancel()
        val ctx = appContext
        if (ctx != null && networkCallbackRegistered) {
            runCatching {
                ctx.getSystemService(ConnectivityManager::class.java)
                    ?.unregisterNetworkCallback(networkCallback)
            }
            networkCallbackRegistered = false
        }
        destroyClient()
        assembler.clear()
    }

    private fun destroyClient() {
        val c = client ?: return
        client = null
        runCatching {
            c.disconnectForcibly(0, 1_000)
        }
        runCatching {
            c.close()
        }
    }
}