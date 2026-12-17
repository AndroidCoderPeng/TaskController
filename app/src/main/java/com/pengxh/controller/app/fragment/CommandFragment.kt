package com.pengxh.controller.app.fragment

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.activity.result.contract.ActivityResultContracts
import com.pengxh.controller.app.R
import com.pengxh.controller.app.adapter.RemoteCmdAdapter
import com.pengxh.controller.app.base.KotlinBaseFragment
import com.pengxh.controller.app.databinding.FragmentCommandBinding
import com.pengxh.controller.app.extensions.bindStateDot
import com.pengxh.controller.app.model.DeviceState
import com.pengxh.controller.app.model.RemoteCmd
import com.pengxh.controller.app.mqtt.protocol.CommandPolicy
import com.pengxh.controller.app.utils.AppConfig
import com.pengxh.controller.app.utils.Constant
import com.pengxh.controller.app.utils.GridSpacingItemDecoration
import com.pengxh.controller.app.view.MainActivity
import com.pengxh.controller.app.view.ScanQrCodeActivity

class CommandFragment : KotlinBaseFragment<FragmentCommandBinding>(),
    MainActivity.MqttStateListener {

    private val cmdMap = mapOf(
        "CLOCK_IN" to "触发一次打卡（不自动重试）",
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
            RemoteCmd(it.cmd, cmdMap[it.cmd] ?: it.cmd)
        }
    }

    private val cmds by lazy { buildCmdList() }
    private var handshakePending = false
    private val qrcodeContract by lazy { ActivityResultContracts.StartActivityForResult() }
    private lateinit var cmdAdapter: RemoteCmdAdapter

    private val scanLauncher = registerForActivityResult(qrcodeContract) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            refreshDeviceCard()
            handshakePending = true
            (requireActivity() as? MainActivity)?.restartMqtt()
        }
    }

    override fun initViewBinding(
        inflater: LayoutInflater,
        container: ViewGroup?
    ): FragmentCommandBinding {
        return FragmentCommandBinding.inflate(inflater, container, false)
    }

    override fun observeRequestState() {

    }

    override fun setupTopBarLayout() {

    }

    override fun initOnCreate(savedInstanceState: Bundle?) {
        (requireActivity() as? MainActivity)?.attachMqttStateListener(this)

        val offset = resources.getDimensionPixelOffset(R.dimen.margin)
        cmdAdapter = RemoteCmdAdapter(cmds) { item ->
            (requireActivity() as? MainActivity)?.sendCommand(item.cmd)
        }
        binding.recyclerView.apply {
            adapter = cmdAdapter
            addItemDecoration(GridSpacingItemDecoration(2, offset, false))
        }
        binding.taskCountView.text = cmds.size.toString()
        refreshDeviceCard()
    }

    override fun initEvent() {
        binding.scanDeviceButton.setOnClickListener {
            Intent(requireContext(), ScanQrCodeActivity::class.java).apply {
                scanLauncher.launch(this)
            }
        }
    }

    override fun onDestroyView() {
        (requireActivity() as? MainActivity)?.detachMqttStateListener(this)
        binding.recyclerView.adapter = null
        super.onDestroyView()
    }

    private fun refreshDeviceCard() {
        val ctlId = AppConfig.loadString(Constant.MQTT_CTL_ID_KEY)
        val broker = AppConfig.loadString(Constant.MQTT_BROKER_KEY)
        binding.ctlIdView.text = if (ctlId.isEmpty()) "" else "ctl-${ctlId.take(4)}"
        binding.brokerView.text = broker
    }

    override fun onConnected() {
        binding.stateCardView.setCardBackgroundColor(requireContext().getColor(R.color.success_soft_color))
        binding.stateTextView.text = "在线"
        binding.stateTextView.setTextColor(requireContext().getColor(R.color.success_color))
        binding.stateTextView.bindStateDot("SUCCESS")
        binding.connectStateView.text = "MQTT 已连接"
        binding.connectStateView.bindStateDot("SUCCESS")
        if (handshakePending) {
            handshakePending = false
            (requireActivity() as? MainActivity)?.sendHandshake()
        }
    }

    override fun onDisconnected() {
        binding.stateCardView.setCardBackgroundColor(requireContext().getColor(R.color.failure_soft_color))
        binding.stateTextView.text = "离线"
        binding.stateTextView.setTextColor(requireContext().getColor(R.color.failure_color))
        binding.stateTextView.bindStateDot("FAILED")
        binding.connectStateView.text = "连接已断开"
        binding.connectStateView.bindStateDot("FAILED")
    }

    override fun onDeviceHello(model: String) {
        binding.deviceView.text = model.ifEmpty { "未知型号" }
    }

    override fun onCommandState(cmd: String, state: String) {
        cmdAdapter.updateState(cmd, state)
    }

    override fun onDeviceState(snapshot: DeviceState) {
        binding.deviceView.text = snapshot.model.ifEmpty { "未知型号" }
    }
}