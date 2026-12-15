package ma.noor.launcher.apps

import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import ma.noor.launcher.R
import ma.noor.launcher.Ui

class AppAdapter(
    private val grid: Boolean,
    private val onClick: (AppEntry) -> Unit,
    private val onMenu: (AppEntry) -> Unit,
    /** وضع الاختيار: يعيد true إذا كان التطبيق معروضاً في الشاشة الرئيسية */
    private val checked: ((AppEntry) -> Boolean)? = null,
) : RecyclerView.Adapter<AppAdapter.VH>() {
    /** معالجة أزرار الريموت (وضع التحريك) */
    var onKey: ((AppEntry, Int, android.view.KeyEvent) -> Boolean)? = null
    /** التطبيق الذي يُحرَّك الآن */
    var moving: String? = null

    var items: List<AppEntry> = emptyList()
        set(v) { field = v; notifyDataSetChanged() }

    init { setHasStableIds(true) }

    override fun getItemId(position: Int) = items[position].pkg.hashCode().toLong()
    override fun getItemCount() = items.size

    class VH(v: View) : RecyclerView.ViewHolder(v) {
        val banner: ImageView = v.findViewById(R.id.banner)
        val iconBox: View = v.findViewById(R.id.iconBox)
        val icon: ImageView = v.findViewById(R.id.icon)
        val label: TextView = v.findViewById(R.id.label)
        val check: ImageView = v.findViewById(R.id.check)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val v = LayoutInflater.from(parent.context).inflate(R.layout.item_app, parent, false)
        if (grid) v.layoutParams = v.layoutParams.apply { width = ViewGroup.LayoutParams.MATCH_PARENT }
        Ui.zoom(v, 1.1f)
        v.clipToOutline = true
        return VH(v)
    }

    override fun onBindViewHolder(h: VH, position: Int) {
        val e = items[position]
        if (e.banner != null) {
            h.banner.setImageDrawable(e.banner)
            h.banner.visibility = View.VISIBLE
            h.iconBox.visibility = View.GONE
        } else {
            h.banner.visibility = View.GONE
            h.iconBox.visibility = View.VISIBLE
            h.icon.setImageDrawable(e.icon)
            h.label.text = e.label
        }
        h.itemView.contentDescription = e.label
        val c = checked
        if (c != null) {
            val on = c(e)
            h.check.visibility = if (on) View.VISIBLE else View.GONE
            h.banner.alpha = if (on) 1f else 0.45f
            h.iconBox.alpha = if (on) 1f else 0.45f
        } else {
            h.check.visibility = View.GONE
            h.banner.alpha = 1f
            h.iconBox.alpha = 1f
        }
        h.itemView.setOnClickListener { onClick(e) }
        h.itemView.setOnLongClickListener { onMenu(e); true }
        h.itemView.alpha = 1f
        h.itemView.isActivated = moving == e.pkg
        h.itemView.setOnKeyListener { _, keyCode, event ->
            val k = onKey
            if (k != null && k(e, keyCode, event)) return@setOnKeyListener true
            if (keyCode == KeyEvent.KEYCODE_MENU && event.action == KeyEvent.ACTION_UP) { onMenu(e); true } else false
        }
    }
}
