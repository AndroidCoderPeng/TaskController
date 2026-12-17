package com.pengxh.controller.app.fragment

import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import com.google.android.material.button.MaterialButton
import com.pengxh.controller.app.BuildConfig
import com.pengxh.controller.app.R
import com.pengxh.controller.app.base.KotlinBaseFragment
import com.pengxh.controller.app.databinding.FragmentSettingBinding
import com.pengxh.controller.app.databinding.SheetSelectTimeoutBinding
import com.pengxh.controller.app.extensions.show
import com.pengxh.controller.app.extensions.showActionSheet
import com.pengxh.controller.app.extensions.showCustomDialog
import com.pengxh.controller.app.utils.AppConfig
import com.pengxh.controller.app.utils.CommandHistoryStore
import com.pengxh.controller.app.utils.Constant
import com.pengxh.controller.app.utils.ScreenshotStore
import com.pengxh.controller.app.widgets.SettingItemView

class SettingFragment : KotlinBaseFragment<FragmentSettingBinding>() {

    private companion object {
        const val DEFAULT_TIMEOUT_SECONDS = 180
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
        binding.autoRetryItem.switchView.isChecked =
            AppConfig.loadBoolean(Constant.AUTO_RETRY_ENABLED_KEY, true)

        binding.versionItem.rightText = BuildConfig.VERSION_NAME
        binding.dataStorageItem.rightText = CommandHistoryStore.cacheSize().let { size ->
            when {
                size < 1024 -> "$size B"
                size < 1024 * 1024 -> "${size / 1024} KB"
                else -> "${size / (1024 * 1024)} MB"
            }
        }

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
        binding.autoRetryItem.switchView.setOnCheckedChangeListener { _, isChecked ->
            AppConfig.saveBoolean(Constant.AUTO_RETRY_ENABLED_KEY, isChecked)
        }

        binding.timeoutItem.setOnClickListener {
            showTimeoutPicker()
        }

        binding.dataStorageItem.setOnClickListener {
            confirmClear()
        }
    }

    private fun confirmClear() {
        requireActivity().showCustomDialog(R.layout.dialog_confirm_clear, false) { view, dialog ->
            view.findViewById<MaterialButton>(R.id.cancelButton).setOnClickListener {
                dialog.dismiss()
            }
            view.findViewById<MaterialButton>(R.id.confirmButton).setOnClickListener {
                dialog.dismiss()
                CommandHistoryStore.clear()
                ScreenshotStore.clear(requireContext())
                binding.dataStorageItem.rightText = "0 B"
                "命令历史已清空".show(requireContext())
            }
        }
    }
}
