package com.pengxh.controller.app.fragment

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import com.pengxh.controller.app.R
import com.pengxh.controller.app.adapter.RemoteCmdAdapter
import com.pengxh.controller.app.databinding.FragmentCommandBinding
import com.pengxh.controller.app.extensions.navigatePageTo
import com.pengxh.controller.app.model.RemoteCmd
import com.pengxh.controller.app.mqtt.protocol.CommandPolicy
import com.pengxh.controller.app.utils.AppConfig
import com.pengxh.controller.app.utils.Constant
import com.pengxh.controller.app.utils.GridSpacingItemDecoration
import com.pengxh.controller.app.view.CommandHistoryActivity
import com.pengxh.controller.app.view.MainActivity
import com.pengxh.controller.app.view.ScanQrCodeActivity

class CommandFragment : Fragment(R.layout.fragment_command), MainActivity.MqttStateListener {

    private var _binding: FragmentCommandBinding? = null
    private val binding get() = _binding!!

    private val cmdMap = mapOf(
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
            RemoteCmd(it.cmd, cmdMap[it.cmd] ?: it.cmd)
        }
    }

    private val cmds by lazy { buildCmdList() }
    private val qrcodeContract by lazy { ActivityResultContracts.StartActivityForResult() }
    private lateinit var cmdAdapter: RemoteCmdAdapter

    private val scanLauncher = registerForActivityResult(qrcodeContract) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            refreshDeviceCard()
            (activity as? MainActivity)?.restartMqtt()
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentCommandBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val offset = resources.getDimensionPixelOffset(R.dimen.margin)
        cmdAdapter = RemoteCmdAdapter(cmds) { item ->
            (activity as? MainActivity)?.sendCommand(item.cmd)
        }
        binding.recyclerView.adapter = cmdAdapter
        binding.recyclerView.addItemDecoration(GridSpacingItemDecoration(2, offset, false))
        binding.taskCountView.text = cmds.size.toString()
        binding.scanDeviceButton.setOnClickListener {
            scanLauncher.launch(Intent(requireContext(), ScanQrCodeActivity::class.java))
        }
        refreshDeviceCard()
        (activity as? MainActivity)?.attachMqttStateListener(this)
    }

    override fun onDestroyView() {
        (activity as? MainActivity)?.detachMqttStateListener(this)
        binding.recyclerView.adapter = null
        _binding = null
        super.onDestroyView()
    }

    private fun refreshDeviceCard() {
        val b = _binding ?: return
        val execId = AppConfig.loadString(Constant.MQTT_EXEC_ID_KEY)
        val ctlId = AppConfig.loadString(Constant.MQTT_CTL_ID_KEY)
        val broker = AppConfig.loadString(Constant.MQTT_BROKER_KEY)
        b.deviceIdView.text = execId.take(8).ifEmpty { "未绑定设备" }
        b.ctlIdView.text = if (ctlId.isEmpty()) "" else "ctl-${ctlId.take(4)}"
        b.brokerView.text = broker
    }

    override fun onConnected() {
        val b = _binding ?: return
        val context = b.root.context
        b.stateTextView.text = "在线"
        b.connectStateView.text = "MQTT 已连接"
        b.stateCardView.setCardBackgroundColor(context.getColor(R.color.success_soft_color))
        b.stateTextView.setTextColor(context.getColor(R.color.success_color))
    }

    override fun onDisconnected() {
        val b = _binding ?: return
        val context = b.root.context
        b.stateTextView.text = "离线"
        b.connectStateView.text = "连接已断开"
        b.stateCardView.setCardBackgroundColor(context.getColor(R.color.failure_soft_color))
        b.stateTextView.setTextColor(context.getColor(R.color.failure_color))
    }

    override fun onCommandState(cmd: String, state: String) {
        cmdAdapter.updateState(cmd, state)
    }
}