package com.pengxh.controller.app.view

import android.graphics.Color
import android.os.Bundle
import android.view.View
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.pengxh.controller.app.R
import com.pengxh.controller.app.adapter.CommandHistoryAdapter
import com.pengxh.controller.app.base.KotlinBaseActivity
import com.pengxh.controller.app.databinding.ActivityCommandHistoryBinding
import com.pengxh.controller.app.utils.CommandHistoryStore

class CommandHistoryActivity : KotlinBaseActivity<ActivityCommandHistoryBinding>() {

    private lateinit var adapter: CommandHistoryAdapter

    override fun initViewBinding(): ActivityCommandHistoryBinding {
        return ActivityCommandHistoryBinding.inflate(layoutInflater)
    }

    override fun setupTopBarLayout() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = Color.TRANSPARENT

        ViewCompat.setOnApplyWindowInsetsListener(binding.rootView) { view, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(view.paddingLeft, systemBars.top, view.paddingRight, systemBars.bottom)
            insets
        }
        WindowInsetsControllerCompat(window, binding.rootView).isAppearanceLightStatusBars = true
        binding.toolbar.setNavigationOnClickListener { finish() }
        binding.toolbar.setOnMenuItemClickListener { item ->
            if (item.itemId == R.id.menu_clear) {
                confirmClear()
                true
            } else {
                false
            }
        }
    }

    override fun initOnCreate(savedInstanceState: Bundle?) {
        adapter = CommandHistoryAdapter(CommandHistoryStore.load())
        binding.recyclerView.adapter = adapter
        refreshEmpty()
    }

    private fun refreshEmpty() {
        binding.emptyView.visibility = if (adapter.itemCount == 0) View.VISIBLE else View.GONE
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

    override fun observeRequestState() {

    }

    override fun initEvent() {

    }
}
