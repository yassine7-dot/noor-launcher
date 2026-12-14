package ma.noor.launcher.radio

import android.graphics.drawable.GradientDrawable
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import ma.noor.launcher.R
import ma.noor.launcher.Ui

class StationAdapter(
    private val onClick: (Station) -> Unit,
    private val onMenu: (Station) -> Unit,
) : RecyclerView.Adapter<StationAdapter.VH>() {

    var items: List<Station> = emptyList()
        set(v) { field = v; notifyDataSetChanged() }

    init { setHasStableIds(true) }

    override fun getItemId(position: Int) = items[position].id.hashCode().toLong()
    override fun getItemCount() = items.size

    fun refreshPlaying() = notifyItemRangeChanged(0, items.size, "playing")

    class VH(v: View) : RecyclerView.ViewHolder(v) {
        val logo: TextView = v.findViewById(R.id.logo)
        val name: TextView = v.findViewById(R.id.name)
        val sub: TextView = v.findViewById(R.id.sub)
        val playing: ImageView = v.findViewById(R.id.playing)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val v = LayoutInflater.from(parent.context).inflate(R.layout.item_station, parent, false)
        Ui.zoom(v, 1.05f)
        return VH(v)
    }

    override fun onBindViewHolder(h: VH, position: Int, payloads: MutableList<Any>) {
        if (payloads.isNotEmpty()) bindPlaying(h, items[position]) else onBindViewHolder(h, position)
    }

    override fun onBindViewHolder(h: VH, position: Int) {
        val s = items[position]
        h.name.text = s.name
        h.sub.text = s.subtitle
        h.logo.text = if (s.kind == Kind.ADD) "+" else initial(s.name)
        h.logo.background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(s.color) }
        bindPlaying(h, s)
        h.itemView.setOnClickListener { onClick(s) }
        h.itemView.setOnLongClickListener { onMenu(s); true }
        h.itemView.setOnKeyListener { _, keyCode, e ->
            if (keyCode == KeyEvent.KEYCODE_MENU && e.action == KeyEvent.ACTION_UP) { onMenu(s); true } else false
        }
    }

    private fun bindPlaying(h: VH, s: Station) {
        h.playing.visibility = if (RadioState.station?.id == s.id && RadioState.isActive) View.VISIBLE else View.GONE
    }

    private fun initial(name: String): String {
        var cleaned = name.replace("الإذاعة", "").replace("إذاعة", "").replace("راديو", "")
            .replace("Radio", "", true).trim()
        if (cleaned.startsWith("ال") && cleaned.length > 2) cleaned = cleaned.substring(2)
        return cleaned.firstOrNull { it.isLetterOrDigit() }?.uppercase() ?: "♪"
    }
}
