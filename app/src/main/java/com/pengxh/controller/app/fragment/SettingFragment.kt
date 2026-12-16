package com.pengxh.controller.app.fragment

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.activity.result.contract.ActivityResultContracts
import com.pengxh.controller.app.BuildConfig
import com.pengxh.controller.app.R
import com.pengxh.controller.app.base.KotlinBaseFragment
import com.pengxh.controller.app.databinding.FragmentSettingBinding
import com.pengxh.controller.app.databinding.SheetSelectTimeoutBinding
import com.pengxh.controller.app.extensions.show
import com.pengxh.controller.app.extensions.showActionSheet
import com.pengxh.controller.app.utils.AppConfig
import com.pengxh.controller.app.utils.Constant
import com.pengxh.controller.app.view.MainActivity
import com.pengxh.controller.app.view.ScanQrCodeActivity
import com.pengxh.controller.app.widgets.SettingItemView

class SettingFragment : KotlinBaseFragment<FragmentSettingBinding>() {

    private companion object {
        const val DEFAULT_TIMEOUT_SECONDS = 180
    }

    private val qrcodeContract by lazy { ActivityResultContracts.StartActivityForResult() }

    private val scanLauncher = registerForActivityResult(qrcodeContract) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            refreshBindingInfo()
            (requireActivity() as? MainActivity)?.restartMqtt()
        }
    }

    override fun initViewBinding(
        inflater: LayoutInflater,
        container: ViewGroup?
    ): FragmentSettingBinding {
        return FragmentSettingBinding.inflate(inflater, container, false)
    }

    override fun setupTopBarLayout() {

    }

    override fun initOnCreate(savedInstanceState: Bundle?) {
        binding.versionItem.rightText = BuildConfig.VERSION_NAME

        // CLOCK_IN 为一次性指令，强制关闭自动重试且不可开启
        binding.clockInRetryItem.switchView.apply {
            isChecked = false
            isEnabled = false
        }
        binding.autoRetryItem.switchView.isChecked =
            AppConfig.loadBoolean(Constant.AUTO_RETRY_ENABLED_KEY, true)

        refreshBindingInfo()
        refreshTimeout()
    }

    override fun onResume() {
        super.onResume()
        refreshBindingInfo()
    }

    private fun refreshBindingInfo() {
        val execId = AppConfig.loadString(Constant.MQTT_EXEC_ID_KEY)
        val roomId = AppConfig.loadString(Constant.MQTT_ROOM_ID_KEY)
        val broker = AppConfig.loadString(Constant.MQTT_BROKER_KEY)
        val bound = roomId.isNotEmpty()

        binding.bindItem.rightText = if (bound) "已绑定" else "未绑定"
        binding.bindItem.rightTextView.setTextColor(
            requireContext().getColor(if (bound) R.color.theme_color else R.color.text_secondary_color)
        )
        binding.deviceIdItem.rightText = if (execId.isEmpty()) "未绑定" else abbreviate(execId)
        binding.roomIdItem.rightText = if (roomId.isEmpty()) "—" else abbreviate(roomId)
        binding.brokerItem.rightText = if (broker.isEmpty()) "—" else abbreviate(broker)
    }

    private fun abbreviate(value: String): String {
        return if (value.length > 24) "${value.take(24)}…" else value
    }

    private fun refreshTimeout() {
        val timeout = AppConfig.loadInt(Constant.COMMAND_TIMEOUT_KEY, DEFAULT_TIMEOUT_SECONDS)
        binding.timeoutItem.rightText = "${timeout}s"
    }

    private fun showTimeoutPicker() {
        val current = AppConfig.loadInt(Constant.COMMAND_TIMEOUT_KEY, DEFAULT_TIMEOUT_SECONDS)
        requireActivity().showActionSheet(R.layout.sheet_select_timeout) { view, dialog ->
            val sheetBinding = SheetSelectTimeoutBinding.bind(view)
            listOf(60, 120, 180, 240, 300).forEach { seconds ->
                val item = SettingItemView(requireContext()).apply {
                    title = "$seconds 秒"
                    itemRightType = SettingItemView.TYPE_SWITCH
                    switchView.isClickable = false
                    switchView.isFocusable = false
                    setOnClickListener {
                        applyTimeout(seconds)
                        dialog.dismiss()
                    }
                }
                item.switchView.isChecked = seconds == current
                sheetBinding.optionsLayout.addView(item)
            }
            sheetBinding.cancelButton.setOnClickListener { dialog.dismiss() }
        }
    }

    private fun applyTimeout(seconds: Int) {
        AppConfig.saveInt(Constant.COMMAND_TIMEOUT_KEY, seconds)
        binding.timeoutItem.rightText = "${seconds}s"
        "终态超时已设为 ${seconds}s".show(requireContext())
    }

    override fun observeRequestState() {

    }

    override fun initEvent() {
        binding.bindItem.setOnClickListener {
            Intent(requireContext(), ScanQrCodeActivity::class.java).apply {
                scanLauncher.launch(this)
            }
        }

        binding.autoRetryItem.switchView.setOnCheckedChangeListener { _, isChecked ->
            AppConfig.saveBoolean(Constant.AUTO_RETRY_ENABLED_KEY, isChecked)
        }

        binding.timeoutItem.setOnClickListener {
            showTimeoutPicker()
        }
    }
}
