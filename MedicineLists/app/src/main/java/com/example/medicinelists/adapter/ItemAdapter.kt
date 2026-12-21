
package com.example.medicinelists.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.example.medicinelists.databinding.ItemListBinding

data class ListItem(
    val id: Long,
    val name: String,
    val description: String
)

class ItemAdapter(
    private val onItemClick: (ListItem) -> Unit,
    private val onEditClick: (ListItem) -> Unit,
    private val onDeleteClick: (ListItem) -> Unit
) : RecyclerView.Adapter<ItemAdapter.ItemViewHolder>() {

    private var items: List<ListItem> = emptyList()

    fun submitList(newItems: List<ListItem>) {
        items = newItems
        notifyDataSetChanged()
    }

    inner class ItemViewHolder(
        private val binding: ItemListBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(item: ListItem) {
            binding.itemName.text = item.name
            binding.itemDescription.text = item.description

            binding.root.setOnClickListener {
                onItemClick(item)
            }

            binding.editButton.setOnClickListener {
                onEditClick(item)
            }

            binding.deleteButton.setOnClickListener {
                onDeleteClick(item)
            }
        }
    }

    override fun onCreateViewHolder(
        parent: ViewGroup,
        viewType: Int
    ): ItemViewHolder {
        val binding = ItemListBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )

        return ItemViewHolder(binding)
    }

    override fun onBindViewHolder(
        holder: ItemViewHolder,
        position: Int
    ) {
        holder.bind(items[position])
    }

    override fun getItemCount(): Int = items.size
}
