package com.pengxh.controller.app.fragment

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import com.pengxh.controller.app.R
import com.pengxh.controller.app.adapter.CommandHistoryAdapter
import com.pengxh.controller.app.base.KotlinBaseFragment
import com.pengxh.controller.app.databinding.FragmentReplyBinding
import com.pengxh.controller.app.utils.CommandHistoryStore

class ReplyFragment : KotlinBaseFragment<FragmentReplyBinding>(){

    private lateinit var adapter: CommandHistoryAdapter

    override fun initViewBinding(
        inflater: LayoutInflater,
        container: ViewGroup?
    ): FragmentReplyBinding {
        return FragmentReplyBinding.inflate(inflater, container, false)
    }

    override fun setupTopBarLayout() {
        
    }

    override fun initOnCreate(savedInstanceState: Bundle?) {
        adapter = CommandHistoryAdapter(CommandHistoryStore.load())
        binding.recyclerView.adapter = adapter
        refreshEmpty()
    }

    private fun refreshEmpty() {
        binding.emptyView.visibility = if (adapter.itemCount == 0) View.VISIBLE else View.GONE
    }

    override fun observeRequestState() {
        
    }

    override fun initEvent() {
        
    }

    private fun confirmClear() {
//        MaterialAlertDialogBuilder(this)
//            .setTitle("清空历史")
//            .setMessage("将清空本机保存的全部命令历史，此操作不可恢复。")
//            .setNegativeButton("取消", null)
//            .setPositiveButton("清空") { _, _ ->
//                CommandHistoryStore.clear()
//                adapter = CommandHistoryAdapter(CommandHistoryStore.load())
//                binding.recyclerView.adapter = adapter
//                refreshEmpty()
//            }
//            .show()
    }
}