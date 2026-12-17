package com.pengxh.controller.app.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.pengxh.controller.app.databinding.ItemRemoteCmdRvLBinding
import com.pengxh.controller.app.extensions.commandName
import com.pengxh.controller.app.extensions.stateColor
import com.pengxh.controller.app.model.RemoteCmd

class RemoteCmdAdapter(
    private val items: List<RemoteCmd>,
    private val onClick: (RemoteCmd) -> Unit
) : RecyclerView.Adapter<RemoteCmdAdapter.VH>() {

    class VH(val binding: ItemRemoteCmdRvLBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val binding = ItemRemoteCmdRvLBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return VH(binding)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        val item = items[position]
        holder.binding.cmdCodeView.text = item.cmd.commandName()
        holder.binding.cmdDescView.text = item.desc
        holder.binding.cmdStateView.text = item.state
        holder.binding.cmdStateView.setTextColor(holder.itemView.context.stateColor(item.state))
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
}