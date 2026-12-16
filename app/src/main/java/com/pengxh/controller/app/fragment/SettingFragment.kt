package com.pengxh.controller.app.fragment

import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import com.pengxh.controller.app.base.KotlinBaseFragment
import com.pengxh.controller.app.databinding.FragmentSettingBinding

class SettingFragment : KotlinBaseFragment<FragmentSettingBinding>() {
    override fun initViewBinding(
        inflater: LayoutInflater,
        container: ViewGroup?
    ): FragmentSettingBinding {
        return FragmentSettingBinding.inflate(inflater, container, false)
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