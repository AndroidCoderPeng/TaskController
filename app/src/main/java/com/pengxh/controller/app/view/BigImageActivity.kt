package com.pengxh.controller.app.view

import android.graphics.Color
import android.os.Bundle
import android.transition.ChangeBounds
import android.transition.ChangeImageTransform
import android.transition.TransitionSet
import android.view.Window
import androidx.activity.OnBackPressedCallback
import androidx.core.view.WindowInsetsControllerCompat
import com.bumptech.glide.Glide
import com.pengxh.controller.app.base.KotlinBaseActivity
import com.pengxh.controller.app.databinding.ActivityBigImageBinding
import com.pengxh.controller.app.utils.ScreenshotStore

class BigImageActivity : KotlinBaseActivity<ActivityBigImageBinding>() {

    override fun onCreate(savedInstanceState: Bundle?) {
        // 启用共享元素过渡 - 必须在 super.onCreate 和 setContentView 之前调用
        window.requestFeature(Window.FEATURE_ACTIVITY_TRANSITIONS)
        super.onCreate(savedInstanceState)
    }

    override fun initViewBinding(): ActivityBigImageBinding {
        return ActivityBigImageBinding.inflate(layoutInflater)
    }

    override fun setupTopBarLayout() {
        // 设置过渡动画
        val transitionSet = TransitionSet().apply {
            addTransition(ChangeBounds())
            addTransition(ChangeImageTransform())
            duration = 300
        }
        window.sharedElementEnterTransition = transitionSet
        window.sharedElementReturnTransition = transitionSet

        // 设置状态栏背景为黑色且图标/文字为浅色
        window.statusBarColor = Color.BLACK
        WindowInsetsControllerCompat(window, window.decorView).isAppearanceLightStatusBars = false
    }

    override fun initOnCreate(savedInstanceState: Bundle?) {
        // 设置共享元素名称
        binding.imageView.transitionName = "shared_image"
        val msgId = intent.getStringExtra("msgId").orEmpty()
        val bitmap = ScreenshotStore.loadBitmap(this, msgId, 1)
        bitmap?.let {
            Glide.with(this).load(it).into(binding.imageView)
        }

        binding.imageView.setOnClickListener {
            finishAfterTransition()
        }

        onBackPressedDispatcher.addCallback(object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                finishAfterTransition()
            }
        })
    }

    override fun observeRequestState() {

    }

    override fun initEvent() {

    }
}