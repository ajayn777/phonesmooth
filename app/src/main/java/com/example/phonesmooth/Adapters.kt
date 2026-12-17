package com.example.phonesmooth

import android.graphics.drawable.Drawable
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import java.io.File

/** One line in a file list: either a group header or a file. */
class Row(val file: File?, val header: String?, var checked: Boolean, val group: Int)

class FileAdapter(
    private val rows: List<Row>,
    private val fmt: (Long) -> String,
    private val onChange: () -> Unit
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    private class HeaderVH(v: View) : RecyclerView.ViewHolder(v) {
        val text: TextView = v.findViewById(R.id.tvHeader)
    }

    private class FileVH(v: View) : RecyclerView.ViewHolder(v) {
        val check: CheckBox = v.findViewById(R.id.cbFile)
        val name: TextView = v.findViewById(R.id.tvFileName)
        val info: TextView = v.findViewById(R.id.tvFileInfo)
        val thumb: ImageView = v.findViewById(R.id.ivThumb)
        val thumbIcon: TextView = v.findViewById(R.id.tvThumbIcon)
    }

    override fun getItemViewType(position: Int): Int =
        if (rows[position].header != null) 0 else 1

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inf = LayoutInflater.from(parent.context)
        return if (viewType == 0) {
            HeaderVH(inf.inflate(R.layout.item_header, parent, false))
        } else {
            FileVH(inf.inflate(R.layout.item_file, parent, false))
        }
    }

    override fun getItemCount(): Int = rows.size

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        val r = rows[position]
        if (holder is HeaderVH) {
            holder.text.text = r.header
        } else if (holder is FileVH) {
            val f = r.file ?: return
            val base = Scanner.root().absolutePath
            val rel = (f.parent ?: "").removePrefix(base)
            holder.name.text = f.name
            Thumbs.load(holder.itemView.context, f, holder.thumb, holder.thumbIcon)
            holder.info.text = fmt(f.length()) + " · " + (if (rel.isEmpty()) "/" else rel)
            holder.check.setOnCheckedChangeListener(null)
            holder.check.isChecked = r.checked
            holder.check.setOnCheckedChangeListener { _, isChecked ->
                r.checked = isChecked
                onChange()
            }
            holder.itemView.setOnClickListener { holder.check.toggle() }
        }
    }
}

class AppRow(
    val label: String,
    val sub: String,
    val pkg: String,
    val icon: Drawable?
)

class AppAdapter(
    private val rows: List<AppRow>,
    private val onClick: (AppRow) -> Unit
) : RecyclerView.Adapter<AppAdapter.VH>() {

    class VH(v: View) : RecyclerView.ViewHolder(v) {
        val icon: ImageView = v.findViewById(R.id.ivAppIcon)
        val name: TextView = v.findViewById(R.id.tvAppName)
        val sub: TextView = v.findViewById(R.id.tvAppSub)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH =
        VH(LayoutInflater.from(parent.context).inflate(R.layout.item_app, parent, false))

    override fun getItemCount(): Int = rows.size

    override fun onBindViewHolder(holder: VH, position: Int) {
        val r = rows[position]
        holder.icon.setImageDrawable(r.icon)
        holder.name.text = r.label
        holder.sub.text = r.sub
        holder.itemView.setOnClickListener { onClick(r) }
    }
}
