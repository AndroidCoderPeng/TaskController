package com.pengxh.controller.app.view

import android.Manifest
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.BitmapFactory
import android.graphics.Color
import android.os.Bundle
import android.util.Log
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.viewpager2.widget.ViewPager2
import com.google.gson.JsonObject
import com.pengxh.controller.app.R
import com.pengxh.controller.app.adapter.RemoteCmdAdapter
import com.pengxh.controller.app.base.KotlinBaseActivity
import com.pengxh.controller.app.databinding.ActivityMainBinding
import com.pengxh.controller.app.extensions.navigatePageTo
import com.pengxh.controller.app.extensions.show
import com.pengxh.controller.app.model.CommandRecord
import com.pengxh.controller.app.model.RemoteCmd
import com.pengxh.controller.app.mqtt.MqttSession
import com.pengxh.controller.app.mqtt.MqttTransport
import com.pengxh.controller.app.mqtt.protocol.CommandPolicy
import com.pengxh.controller.app.mqtt.protocol.EventFrame
import com.pengxh.controller.app.utils.AppConfig
import com.pengxh.controller.app.utils.CommandHistoryStore
import com.pengxh.controller.app.utils.Constant
import com.pengxh.controller.app.utils.CustomWorkdayManager
import com.pengxh.controller.app.utils.GridSpacingItemDecoration
import kotlinx.coroutines.launch
import org.json.JSONObject
import pub.devrel.easypermissions.EasyPermissions
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

class MainActivity : KotlinBaseActivity<ActivityMainBinding>(),
    EasyPermissions.PermissionCallbacks, MqttTransport.TransportListener,
    MqttSession.SessionListener {

    companion object {
        private val CMD_DESC = mapOf(
            "CLOCK_IN" to "触发一次打卡（不可自动重试）",
            "START_TASK" to "启动循环任务",
            "STOP_TASK" to "停止循环任务（仅当天）",
            "RECYCLE_ON" to "开启周期循环标志位",
            "RECYCLE_OFF" to "永久暂停循环，直到再次开启",
            "SCREEN_OFF" to "开启伪装灭屏模式",
            "SCREEN_ON" to "退出伪装灭屏模式",
            "ATTENDANCE_LOG" to "导出当天考勤记录",
            "STATUS" to "查询任务/服务/电量/版本",
            "SCREENSHOT" to "截取目标应用屏幕并回传"
        )

        fun buildCmdList(): MutableList<RemoteCmd> {
            return CommandPolicy.entries.mapTo(mutableListOf()) {
                RemoteCmd(it.cmd, CMD_DESC[it.cmd] ?: it.cmd)
            }
        }
    }

    private val kTag = "MainActivity"
    private val permissionsCode = 10001
    private val fragments = arrayOfNulls<Fragment>(3)

    private val qrcodeContract by lazy { ActivityResultContracts.StartActivityForResult() }
    private val offset by lazy { resources.getDimensionPixelOffset(R.dimen.margin) }
    private lateinit var session: MqttSession
    private lateinit var cmdAdapter: RemoteCmdAdapter
    private val cmds = buildCmdList()

    // cmdId -> cmd，回执只带 re=cmdId，用它反查是哪条指令
    private val pendingCmds = mutableMapOf<String, String>()
    private val receivedImages = HashMap<String, ByteArray>()

    override fun initViewBinding(): ActivityMainBinding {
        return ActivityMainBinding.inflate(layoutInflater)
    }

    override fun setupTopBarLayout() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = Color.TRANSPARENT

        ViewCompat.setOnApplyWindowInsetsListener(binding.toolbar) { view, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(view.paddingLeft, systemBars.top, view.paddingRight, 0)
            insets
        }

        ViewCompat.setOnApplyWindowInsetsListener(binding.recyclerView) { view, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(view.paddingLeft, 0, view.paddingRight, systemBars.bottom)
            insets
        }

        WindowInsetsControllerCompat(window, binding.rootView).isAppearanceLightStatusBars = true

        // 绑定之后数据同步再刷新标题
        updateToolbarTitle("")
    }

    private fun updateToolbarTitle(dayFlag: String?) {
        val today = LocalDate.now(ZoneId.of(Constant.CHINA_ZONE_ID))
        val text = if (dayFlag.isNullOrBlank()) {
            String.format(
                Locale.CHINA, "%04d年%02d月%02d日 %s",
                today.year,
                today.monthValue,
                today.dayOfMonth, CustomWorkdayManager.getDayLabel(today.dayOfWeek)
            )
        } else {
            String.format(
                Locale.CHINA, "%04d年%02d月%02d日 %s（%s）",
                today.year,
                today.monthValue,
                today.dayOfMonth, CustomWorkdayManager.getDayLabel(today.dayOfWeek), dayFlag
            )
        }
        binding.toolbar.title = text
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

//        binding.viewPager.adapter = TabPageViewAdapter(supportFragmentManager, fragmentPages)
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
        cmdAdapter = RemoteCmdAdapter(cmds) {
            sendCommand(it)
        }
        binding.recyclerView.apply {
            adapter = cmdAdapter
            addItemDecoration(GridSpacingItemDecoration(2, offset, false))
        }
        binding.taskCountView.text = cmds.size.toString()

        refreshDeviceCard()
        MqttTransport.start(this, this)
    }

    private fun sendCommand(item: RemoteCmd) {
        if (AppConfig.loadString(Constant.MQTT_ROOM_ID_KEY).isEmpty()) {
            "请先扫码绑定设备".show(this)
            return
        }
        val json = session.buildCommand(item.cmd)
        val cmdId = runCatching {
            JSONObject(json).optString("cmdId", "")
        }.getOrDefault("")
        if (cmdId.isNotEmpty()) {
            pendingCmds[cmdId] = item.cmd
            CommandHistoryStore.add(
                CommandRecord(
                    cmdId, item.cmd, "发送中", "", System.currentTimeMillis()
                )
            )
        }
        cmdAdapter.updateState(item.cmd, "发送中")
        lifecycleScope.launch {
            val ok = MqttTransport.publish(json)
            if (!ok) {
                cmdAdapter.updateState(item.cmd, "待发送")
                if (cmdId.isNotEmpty()) CommandHistoryStore.update(cmdId, "待发送", "")
                "指令下发失败".show(this@MainActivity)
            }
        }
    }

    private fun refreshDeviceCard() {
        val execId = AppConfig.loadString(Constant.MQTT_EXEC_ID_KEY)
        val ctlId = AppConfig.loadString(Constant.MQTT_CTL_ID_KEY)
        val broker = AppConfig.loadString(Constant.MQTT_BROKER_KEY)
        binding.deviceIdView.text = execId.take(8).ifEmpty { getString(R.string.app_name) }
        binding.ctlIdView.text = if (ctlId.isEmpty()) "" else "ctl-${ctlId.take(4)}"
        binding.brokerView.text = broker
    }

    override fun onConnected() {
        binding.stateTextView.text = "在线"
        binding.connectStateView.text = "MQTT 已连接"
        binding.stateCardView.setCardBackgroundColor(getColor(R.color.success_soft_color))
        binding.stateTextView.setTextColor(getColor(R.color.success_color))
    }

    override fun onMessage(json: JsonObject) {
        session.onMessage(json)
    }

    override fun onImage(msgId: String, bytes: ByteArray) {
        receivedImages[msgId] = bytes
        Log.d(kTag, "收到截图 msgId=$msgId，大小 ${bytes.size} 字节")
        val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return
    }

    override fun onConnectionLost() {
        binding.stateTextView.text = "离线"
        binding.connectStateView.text = "连接已断开"
        binding.stateCardView.setCardBackgroundColor(getColor(R.color.failure_soft_color))
        binding.stateTextView.setTextColor(getColor(R.color.failure_color))
    }

    override fun onReceipt(cmdId: String, state: String, text: String, image: JsonObject?) {
        CommandHistoryStore.update(cmdId, state, text)
        val cmd = pendingCmds.remove(cmdId) ?: return
        cmdAdapter.updateState(cmd, state)
        val msgId = image?.get("msgId")?.takeIf {
            it.isJsonPrimitive
        }?.asString
        Log.d(kTag, "回执 $cmd -> $state: $text${if (msgId != null) " image=$msgId" else ""}")
    }

    override fun onEvent(frame: EventFrame) {
        Log.d(kTag, "事件 ${frame.event}: ${frame.title} - ${frame.text}")
    }

    override fun onStateSnapshot(json: JsonObject) {
        Log.d(kTag, "state 快照: $json")
    }

    override fun observeRequestState() {

    }

    override fun initEvent() {
        binding.bottomNavigation.setOnItemSelectedListener { item ->
            binding.viewPager.currentItem = when (item.itemId) {
                R.id.nav_command -> 0
                R.id.nav_reply -> 1
                R.id.nav_setting -> 2
                else -> return@setOnItemSelectedListener false
            }
            true
        }

        binding.viewPager.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                binding.bottomNavigation.menu.getItem(position).isChecked = true
            }
        })

        binding.scanDeviceButton.setOnClickListener {
            Intent(this, ScanQrCodeActivity::class.java).apply {
                qrcodeLauncher.launch(this)
            }
        }

        binding.historyView.setOnClickListener {
            navigatePageTo<CommandHistoryActivity>()
        }
    }

    private val qrcodeLauncher = registerForActivityResult(qrcodeContract) { result ->
        if (result.resultCode == RESULT_OK) {
            refreshDeviceCard()
            MqttTransport.start(this, this)
        }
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
//        AlertMessageDialog.Builder()
//            .setContext(this)
//            .setTitle("提示")
//            .setMessage("请手动授予\n${perms.joinToString("\n")}\n权限或者重启应用获取权限")
//            .setPositiveButton("确定")
//            .setOnDialogButtonClickListener(object :
//                AlertMessageDialog.OnDialogButtonClickListener {
//                override fun onConfirmClick() {
//                    finish()
//                }
//            }).build().show()
    }

    override fun onDestroy() {
        MqttTransport.stop()
        super.onDestroy()
    }
}