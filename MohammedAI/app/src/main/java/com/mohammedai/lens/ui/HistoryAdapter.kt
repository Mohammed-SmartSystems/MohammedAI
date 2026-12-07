package com.mohammedai.lens.ui

import android.graphics.BitmapFactory
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.mohammedai.lens.R
import com.mohammedai.lens.data.local.LensResultEntity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class HistoryAdapter(
    private val onClick: (LensResultEntity) -> Unit
) : RecyclerView.Adapter<HistoryAdapter.Holder>() {

    private var items: List<LensResultEntity> = emptyList()
    private val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())

    fun submitList(newItems: List<LensResultEntity>) {
        items = newItems
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
        val v = LayoutInflater.from(parent.context).inflate(R.layout.item_history, parent, false)
        return Holder(v)
    }

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val item = items[position]
        holder.title.text = item.title
        holder.summary.text = item.summary
        holder.date.text = dateFormat.format(Date(item.createdAtMillis))
        val bmp = BitmapFactory.decodeFile(item.imagePath)
        if (bmp != null) {
            holder.thumb.setImageBitmap(bmp)
        } else {
            holder.thumb.setImageResource(R.drawable.ic_smart_lens_tile)
        }
        holder.itemView.setOnClickListener { onClick(item) }
    }

    override fun getItemCount(): Int = items.size

    class Holder(view: View) : RecyclerView.ViewHolder(view) {
        val thumb: ImageView = view.findViewById(R.id.ivThumb)
        val title: TextView = view.findViewById(R.id.tvItemTitle)
        val summary: TextView = view.findViewById(R.id.tvItemSummary)
        val date: TextView = view.findViewById(R.id.tvItemDate)
    }
}
