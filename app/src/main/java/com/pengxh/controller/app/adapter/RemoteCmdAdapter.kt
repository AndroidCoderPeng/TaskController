package com.pengxh.controller.app.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.pengxh.controller.app.R
import com.pengxh.controller.app.databinding.ItemRemoteCmdRvGBinding
import com.pengxh.controller.app.model.RemoteCmd

class RemoteCmdAdapter(
    private val items: List<RemoteCmd>,
    private val onClick: (RemoteCmd) -> Unit
) : RecyclerView.Adapter<RemoteCmdAdapter.VH>() {

    class VH(val binding: ItemRemoteCmdRvGBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val binding = ItemRemoteCmdRvGBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return VH(binding)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        val item = items[position]
        holder.binding.cmdCodeView.text = item.cmd
        holder.binding.cmdDescView.text = item.desc
        holder.binding.cmdStateView.text = item.state
        holder.binding.cmdStateView.setTextColor(stateColor(item.state, holder.itemView.context))
        holder.itemView.setOnClickListener { onClick(item) }
    }

    override fun getItemCount(): Int = items.size

    fun updateState(cmd: String, state: String) {
        val index = items.indexOfFirst { it.cmd == cmd }
        if (index >= 0) {
            items[index].state = state
            notifyItemChanged(index)
        }
    }

    private fun stateColor(state: String, context: android.content.Context): Int {
        val colorRes = when (state) {
            "SUCCESS" -> R.color.success_color
            "FAILED", "DENIED" -> R.color.failure_color
            "ACKED", "RUNNING", "发送中" -> R.color.theme_color
            else -> R.color.text_secondary_color
        }
        return androidx.core.content.ContextCompat.getColor(context, colorRes)
    }
}