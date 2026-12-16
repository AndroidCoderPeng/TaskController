package com.pengxh.controller.app.adapter

import android.annotation.SuppressLint
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.pengxh.controller.app.databinding.ItemReplyHistoryRvLBinding
import com.pengxh.controller.app.extensions.stateColor
import com.pengxh.controller.app.model.CommandRecord
import com.pengxh.controller.app.utils.Constant
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class ReplyHistoryAdapter : RecyclerView.Adapter<ReplyHistoryAdapter.VH>() {

    private val items = mutableListOf<CommandRecord>()
    private val timeFormatter = DateTimeFormatter.ofPattern("MM-dd HH:mm:ss")

    class VH(val binding: ItemReplyHistoryRvLBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val binding = ItemReplyHistoryRvLBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return VH(binding)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        val item = items[position]
        holder.binding.cmdCodeView.text = item.cmd
        holder.binding.cmdStateView.text = item.state
        holder.binding.cmdStateView.setTextColor(holder.itemView.context.stateColor(item.state))
        holder.binding.cmdTimeView.text = Instant.ofEpochMilli(item.ts)
            .atZone(ZoneId.of(Constant.CHINA_ZONE_ID))
            .format(timeFormatter)
        holder.binding.cmdReplyView.text = item.reply
        holder.binding.cmdReplyView.visibility =
            if (item.reply.isEmpty()) View.GONE else View.VISIBLE
    }

    override fun getItemCount(): Int = items.size

    @SuppressLint("NotifyDataSetChanged")
    fun refresh(newItems: List<CommandRecord>) {
        items.clear()
        items.addAll(newItems)
        notifyDataSetChanged()
    }

    fun append(newItems: List<CommandRecord>) {
        if (newItems.isEmpty()) return
        val start = items.size
        items.addAll(newItems)
        notifyItemRangeInserted(start, newItems.size)
    }
}
