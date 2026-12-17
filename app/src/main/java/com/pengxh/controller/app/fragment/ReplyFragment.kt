package com.pengxh.controller.app.fragment

import android.app.ActivityOptions
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import com.pengxh.controller.app.adapter.ReplyHistoryAdapter
import com.pengxh.controller.app.base.KotlinBaseFragment
import com.pengxh.controller.app.databinding.FragmentReplyBinding
import com.pengxh.controller.app.model.CommandRecord
import com.pengxh.controller.app.utils.CommandHistoryStore
import com.pengxh.controller.app.view.BigImageActivity

class ReplyFragment : KotlinBaseFragment<FragmentReplyBinding>() {

    private companion object {
        const val PAGE_SIZE = 20
    }

    private lateinit var adapter: ReplyHistoryAdapter
    private val allRecords = mutableListOf<CommandRecord>()
    private var loadedCount = 0

    override fun initViewBinding(
        inflater: LayoutInflater,
        container: ViewGroup?
    ): FragmentReplyBinding {
        return FragmentReplyBinding.inflate(inflater, container, false)
    }

    override fun setupTopBarLayout() {

    }

    override fun initOnCreate(savedInstanceState: Bundle?) {
        adapter = ReplyHistoryAdapter(
            onImageClick = { msgId, sourceView ->
                sourceView.transitionName = "shared_image"
                val intent = Intent(requireContext(), BigImageActivity::class.java).apply {
                    putExtra("msgId", msgId)
                }
                val options = ActivityOptions.makeSceneTransitionAnimation(
                    requireActivity(),
                    sourceView,
                    "shared_image"
                )
                startActivity(intent, options.toBundle())
            },
            onLongClick = { record ->
                CommandHistoryStore.delete(record)
                refreshData()
            })
        binding.recyclerView.adapter = adapter
        refreshData()
    }

    private fun refreshData() {
        allRecords.clear()
        allRecords.addAll(CommandHistoryStore.load())
        loadedCount = 0
        adapter.refresh(emptyList())
        binding.refreshView.resetNoMoreData()
        loadNextPage()
        binding.refreshView.finishRefresh()
        refreshEmpty()
    }

    private fun loadNextPage() {
        if (loadedCount >= allRecords.size) {
            binding.refreshView.finishLoadMoreWithNoMoreData()
            return
        }
        val end = (loadedCount + PAGE_SIZE).coerceAtMost(allRecords.size)
        val page = allRecords.subList(loadedCount, end).toList()
        loadedCount = end
        adapter.append(page)
        refreshEmpty()
        if (loadedCount >= allRecords.size) {
            binding.refreshView.finishLoadMoreWithNoMoreData()
        } else {
            binding.refreshView.finishLoadMore()
        }
    }

    private fun refreshEmpty() {
        binding.emptyView.visibility = if (adapter.itemCount == 0) View.VISIBLE else View.GONE
    }

    override fun observeRequestState() {

    }

    override fun initEvent() {
        binding.refreshView.setOnRefreshListener {
            refreshData()
        }

        binding.refreshView.setOnLoadMoreListener {
            loadNextPage()
        }
    }

    override fun onResume() {
        super.onResume()
        if (::adapter.isInitialized) refreshData()
    }
}