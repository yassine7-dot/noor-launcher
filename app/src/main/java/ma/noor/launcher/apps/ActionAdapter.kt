package ma.noor.launcher.apps

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import ma.noor.launcher.R
import ma.noor.launcher.Ui

/** أزرار «إضافة» و«الكل» في آخر صف التطبيقات (تظهر بعد آخر تطبيق). */
class ActionAdapter(private val actions: List<Triple<Int, String, () -> Unit>>) :
    RecyclerView.Adapter<ActionAdapter.VH>() {

    class VH(v: View) : RecyclerView.ViewHolder(v) {
        val banner: ImageView = v.findViewById(R.id.banner)
        val iconBox: View = v.findViewById(R.id.iconBox)
        val icon: ImageView = v.findViewById(R.id.icon)
        val label: TextView = v.findViewById(R.id.label)
    }

    override fun getItemCount() = actions.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val v = LayoutInflater.from(parent.context).inflate(R.layout.item_dock, parent, false)
        Ui.zoom(v, 1.1f)
        v.clipToOutline = true
        return VH(v)
    }

    override fun onBindViewHolder(h: VH, position: Int) {
        val (icon, label, click) = actions[position]
        h.banner.visibility = View.GONE
        h.iconBox.visibility = View.VISIBLE
        h.icon.setImageResource(icon)
        h.label.text = label
        h.itemView.contentDescription = label
        h.itemView.setOnClickListener { click() }
    }
}
