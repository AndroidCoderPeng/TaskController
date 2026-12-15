package com.pengxh.controller.app.view

import android.graphics.Color
import android.os.Bundle
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.pengxh.controller.app.base.KotlinBaseActivity
import com.pengxh.controller.app.databinding.ActivityMainBinding
import com.pengxh.controller.app.utils.Constant
import com.pengxh.controller.app.utils.CustomWorkdayManager
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

class MainActivity : KotlinBaseActivity<ActivityMainBinding>() {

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

    override fun initOnCreate(savedInstanceState: Bundle?) {

    }

    override fun observeRequestState() {

    }

    override fun initEvent() {
        binding.scanDeviceButton.setOnClickListener {

        }
    }
}