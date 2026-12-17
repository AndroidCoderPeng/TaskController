package com.pengxh.controller.app.view

import android.Manifest
import android.content.res.ColorStateList
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.view.get
import androidx.lifecycle.lifecycleScope
import androidx.viewpager2.widget.ViewPager2
import com.google.android.material.button.MaterialButton
import com.google.gson.JsonObject
import com.pengxh.controller.app.R
import com.pengxh.controller.app.adapter.TabPageViewAdapter
import com.pengxh.controller.app.base.KotlinBaseActivity
import com.pengxh.controller.app.databinding.ActivityMainBinding
import com.pengxh.controller.app.extensions.show
import com.pengxh.controller.app.extensions.showCustomDialog
import com.pengxh.controller.app.model.CommandRecord
import com.pengxh.controller.app.model.DeviceState
import com.pengxh.controller.app.mqtt.MqttSession
import com.pengxh.controller.app.mqtt.MqttTransport
import com.pengxh.controller.app.mqtt.protocol.EventFrame
import com.pengxh.controller.app.utils.AppConfig
import com.pengxh.controller.app.utils.CommandHistoryStore
import com.pengxh.controller.app.utils.Constant
import com.pengxh.controller.app.utils.Notifier
import com.pengxh.controller.app.utils.ScreenshotStore
import kotlinx.coroutines.launch
import org.json.JSONObject
import pub.devrel.easypermissions.EasyPermissions

class MainActivity : KotlinBaseActivity<ActivityMainBinding>(),
    EasyPermissions.PermissionCallbacks, MqttTransport.TransportListener,
    MqttSession.SessionListener {

    interface MqttStateListener {
        fun onConnected()
        fun onDisconnected()
        fun onDeviceHello(model: String)
        fun onCommandState(cmd: String, state: String)
        fun onDeviceState(snapshot: DeviceState)
    }

    private val kTag = "MainActivity"
    private val permissionsCode = 10001

    private lateinit var session: MqttSession
    private var stateListener: MqttStateListener? = null
    private var mqttConnected = false

    private val pendingCmds = mutableMapOf<String, String>()

    override fun initViewBinding(): ActivityMainBinding {
        return ActivityMainBinding.inflate(layoutInflater)
    }

    override fun setupTopBarLayout() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = getColor(R.color.back_ground_color)

        ViewCompat.setOnApplyWindowInsetsListener(binding.rootView) { view, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(view.paddingLeft, systemBars.top, view.paddingRight, 0)
            insets
        }

        WindowInsetsControllerCompat(window, binding.rootView).isAppearanceLightStatusBars = true
    }

    /**
     * 构建用户权限列表
     * 先添加通用权限，再根据Android版本添加特定权限
     */
    private fun buildUserPermissions(): Array<String> {
        val commonPermissions = arrayOf(
            Manifest.permission.ACCESS_COARSE_LOCATION,
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.CAMERA
        )
        return commonPermissions
    }

    override fun initOnCreate(savedInstanceState: Bundle?) {
        val permissions = buildUserPermissions()
        if (!EasyPermissions.hasPermissions(this, *permissions)) {
            EasyPermissions.requestPermissions(
                this,
                "${resources.getString(R.string.app_name)}需要获取必要权限",
                permissionsCode,
                *permissions
            )
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        binding.viewPager.adapter = TabPageViewAdapter(this)
        binding.viewPager.offscreenPageLimit = 2

        val iconColorStateList = ColorStateList(
            arrayOf(
                intArrayOf(android.R.attr.state_checked),
                intArrayOf(),
                intArrayOf(),
                intArrayOf()
            ),
            intArrayOf(
                getColor(R.color.theme_color),
                getColor(R.color.text_default_color),
                getColor(R.color.text_default_color),
                getColor(R.color.text_default_color)
            )
        )
        binding.bottomNavigation.itemIconTintList = iconColorStateList

        session = MqttSession(this)
        MqttTransport.start(this, this)
    }

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (!granted) {
                "未授予通知权限，受控端通知将无法弹出".show(this)
            }
        }

    fun attachMqttStateListener(listener: MqttStateListener) {
        stateListener = listener
        if (mqttConnected) {
            listener.onConnected()
        } else {
            listener.onDisconnected()
        }
    }

    fun detachMqttStateListener(listener: MqttStateListener) {
        if (stateListener === listener) {
            stateListener = null
        }
    }

    fun restartMqtt() {
        MqttTransport.start(this, this)
    }

    fun sendHandshake() {
        val json = session.buildCommand("STATUS")
        lifecycleScope.launch {
            MqttTransport.publish(json)
        }
    }

    fun sendCommand(cmd: String) {
        if (AppConfig.loadString(Constant.MQTT_ROOM_ID_KEY).isEmpty()) {
            "请先扫码绑定设备".show(this)
            return
        }
        val json = session.buildCommand(cmd)
        val cmdId = runCatching {
            JSONObject(json).optString("cmdId", "")
        }.getOrDefault("")
        if (cmdId.isNotEmpty()) {
            pendingCmds[cmdId] = cmd
            CommandHistoryStore.add(
                CommandRecord(
                    cmdId, cmd, "发送中", "", System.currentTimeMillis()
                )
            )
        }
        stateListener?.onCommandState(cmd, "发送中")
        lifecycleScope.launch {
            val ok = MqttTransport.publish(json)
            if (!ok) {
                stateListener?.onCommandState(cmd, "待发送")
                if (cmdId.isNotEmpty()) {
                    CommandHistoryStore.update(cmdId, "待发送", "")
                }
                "指令下发失败".show(this@MainActivity)
            }
        }
    }

    override fun onConnected() {
        mqttConnected = true
        stateListener?.onConnected()
    }

    override fun onMessage(json: JsonObject) {
        session.onMessage(json)
    }

    override fun onImage(msgId: String, bytes: ByteArray) {
        ScreenshotStore.save(this, msgId, bytes)
        Log.d(kTag, "截图已落盘 msgId=$msgId，大小 ${bytes.size} 字节")
    }

    override fun onConnectionLost() {
        mqttConnected = false
        stateListener?.onDisconnected()
    }

    override fun onReceipt(cmdId: String, state: String, text: String, image: JsonObject?) {
        val msgId = image?.get("msgId")?.takeIf { it.isJsonPrimitive }?.asString
        if (!msgId.isNullOrEmpty()) CommandHistoryStore.updateImage(cmdId, msgId)
        CommandHistoryStore.update(cmdId, state, text)
        val cmd = pendingCmds.remove(cmdId) ?: return
        stateListener?.onCommandState(cmd, state)
        Log.d(kTag, "回执 $cmd -> $state: $text${if (msgId != null) " image=$msgId" else ""}")
    }

    /**
     * 事件 NOTIFY: 任务执行通知 - 准备执行第 1 个任务
     * 计划时间：18:00:00
     * 实际时间：18:03:21
     * */
    override fun onEvent(frame: EventFrame) {
        Log.d(kTag, "事件 ${frame.event}: ${frame.title} - ${frame.text}")
        if (frame.event == EventFrame.EVENT_NOTIFY) {
            // POST 系统通知栏
            Notifier.post(this, frame.title, frame.text)

            // 记录到指令历史
//            CommandHistoryStore.add(
//                CommandRecord(
//                    cmdId = "",
//                    cmd = "NOTIFY",
//                    state = "通知",
//                    text = frame.text,
//                    ts = frame.ts
//                )
//            )
        }
    }

    /**
     * 第一次连接
     * {
     *   "cmd": "HELLO",
     *   "args": {
     *     "execId": "......",
     *     "proto": 1,
     *     "model": "PHP110"
     *   }
     * }
     *
     * 心跳
     * {
     *   "online": true,
     *   "execId": "......",
     *   "proto": 1,
     *   "model": "PHP110",
     *   "taskRunning": false,
     *   "notifListener": true,
     *   "projection": false,
     *   "battery": 68,
     *   "endpoint": ".......",
     *   "ts": 1797488232434
     * }
     * */
    override fun onStateSnapshot(json: JsonObject) {
        // 提取设备电量以及在线状态信息
        val cmd = json.get("cmd")?.takeIf {
            it.isJsonPrimitive
        }?.asString?.takeIf { it.isNotEmpty() }
        if (cmd.isNullOrEmpty()) {
            stateListener?.onDeviceState(
                DeviceState(
                    online = json.get("online")?.takeIf { it.isJsonPrimitive }?.asBoolean ?: false,
                    execId = json.get("execId")?.takeIf { it.isJsonPrimitive }?.asString ?: "",
                    model = json.get("model")?.takeIf { it.isJsonPrimitive }?.asString ?: "",
                    taskRunning = json.get("taskRunning")?.takeIf { it.isJsonPrimitive }?.asBoolean
                        ?: false,
                    notifListener = json.get("notifListener")
                        ?.takeIf { it.isJsonPrimitive }?.asBoolean ?: false,
                    projection = json.get("projection")?.takeIf { it.isJsonPrimitive }?.asBoolean
                        ?: false,
                    battery = json.get("battery")?.takeIf { it.isJsonPrimitive }?.asInt ?: -1,
                    endpoint = json.get("endpoint")?.takeIf { it.isJsonPrimitive }?.asString ?: "",
                    ts = json.get("ts")?.takeIf { it.isJsonPrimitive }?.asLong ?: 0L
                )
            )
        } else {
            val args = json.get("args")?.takeIf {
                it.isJsonObject
            }?.asJsonObject ?: JsonObject()
            val model = args.get("model")?.takeIf { it.isJsonPrimitive }?.asString ?: "未知型号"
            stateListener?.onDeviceHello(model)
        }
    }

    override fun observeRequestState() {

    }

    override fun initEvent() {
        binding.bottomNavigation.setOnItemSelectedListener { item ->
            val index = when (item.itemId) {
                R.id.nav_command -> 0
                R.id.nav_reply -> 1
                R.id.nav_setting -> 2
                else -> return@setOnItemSelectedListener false
            }
            binding.viewPager.currentItem = index
            true
        }

        binding.viewPager.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                binding.bottomNavigation.menu[position].isChecked = true
            }
        })
    }

    override fun onRequestPermissionsResult(
        requestCode: Int, permissions: Array<out String>, grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        EasyPermissions.onRequestPermissionsResult(requestCode, permissions, grantResults, this)
    }

    override fun onPermissionsGranted(requestCode: Int, perms: MutableList<String>) {

    }

    override fun onPermissionsDenied(requestCode: Int, perms: MutableList<String>) {
        showCustomDialog(R.layout.dialog_permission_denied, false) { view, dialog ->
            view.findViewById<TextView>(R.id.messageView).text =
                "缺少必要权限：${perms.joinToString("、") { it.permissionLabel() }}\n请前往系统设置手动授予后重试。"
            view.findViewById<MaterialButton>(R.id.cancelButton).setOnClickListener {
                dialog.dismiss()
            }
            view.findViewById<MaterialButton>(R.id.confirmButton).setOnClickListener {
                dialog.dismiss()
                finish()
            }
        }
    }

    private fun String.permissionLabel(): String = when (this) {
        Manifest.permission.CAMERA -> "相机"
        Manifest.permission.ACCESS_FINE_LOCATION,
        Manifest.permission.ACCESS_COARSE_LOCATION -> "位置信息"

        else -> this
    }

    override fun onDestroy() {
        MqttTransport.stop()
        super.onDestroy()
    }
}