package com.pengxh.controller.app.view

import android.os.Bundle
import com.pengxh.controller.app.base.KotlinBaseActivity
import com.pengxh.controller.app.databinding.ActivityMainBinding

class MainActivity : KotlinBaseActivity<ActivityMainBinding>() {
    override fun initViewBinding(): ActivityMainBinding {
        return ActivityMainBinding.inflate(layoutInflater)
    }

    override fun setupTopBarLayout() {

    }

    override fun initOnCreate(savedInstanceState: Bundle?) {

    }

    override fun observeRequestState() {

    }

    override fun initEvent() {

    }
}