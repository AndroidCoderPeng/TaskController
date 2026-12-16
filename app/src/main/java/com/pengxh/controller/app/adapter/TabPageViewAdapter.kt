package com.pengxh.controller.app.adapter

import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentActivity
import androidx.viewpager2.adapter.FragmentStateAdapter
import com.pengxh.controller.app.fragment.CommandFragment
import com.pengxh.controller.app.fragment.ReplyFragment
import com.pengxh.controller.app.fragment.SettingFragment

class TabPageViewAdapter(activity: FragmentActivity) : FragmentStateAdapter(activity) {
    override fun getItemCount(): Int = 3

    override fun createFragment(position: Int): Fragment = when (position) {
        0 -> CommandFragment()
        1 -> ReplyFragment()
        else -> SettingFragment()
    }
}