package com.example.shortcutpwahelper.ui

import android.graphics.BitmapFactory
import android.util.Base64
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.shortcutpwahelper.databinding.ItemShortcutBinding
import com.example.shortcutpwahelper.model.ShortcutEntry

class ShortcutAdapter(
    private val onSelectionChanged: (id: Long, selected: Boolean) -> Unit
) : ListAdapter<ShortcutEntry, ShortcutAdapter.ViewHolder>(DIFF) {

    private val deselectedIds = mutableSetOf<Long>()

    fun setDeselectedIds(ids: Set<Long>) {
        deselectedIds.clear()
        deselectedIds.addAll(ids)
        notifyDataSetChanged()
    }

    inner class ViewHolder(private val binding: ItemShortcutBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(entry: ShortcutEntry) {
            binding.tvLabel.text = entry.label
            binding.tvUrl.text = entry.url
            binding.cbSelected.isChecked = entry.id !in deselectedIds

            // Decode icon synchronously — icons are small launcher-size blobs
            val icon = entry.iconBase64?.let { b64 ->
                try {
                    val bytes = Base64.decode(b64, Base64.NO_WRAP)
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                } catch (_: Exception) { null }
            }
            if (icon != null) {
                binding.ivIcon.setImageBitmap(icon)
            } else {
                binding.ivIcon.setImageResource(android.R.drawable.sym_def_app_icon)
            }

            binding.cbSelected.setOnCheckedChangeListener { _, isChecked ->
                onSelectionChanged(entry.id, isChecked)
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemShortcutBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<ShortcutEntry>() {
            override fun areItemsTheSame(a: ShortcutEntry, b: ShortcutEntry) = a.id == b.id
            override fun areContentsTheSame(a: ShortcutEntry, b: ShortcutEntry) = a == b
        }
    }
}
