package com.example.androidriyaraikwar

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.riskchecker.AppInfo

/** Shows the apps returned by the permission search. [onAppClick] runs when a row is tapped. */
class AppAdapter(
    private val onAppClick: (AppInfo) -> Unit
) : RecyclerView.Adapter<AppAdapter.AppViewHolder>() {

    private var apps: List<AppInfo> = emptyList()

    fun submit(newApps: List<AppInfo>) {
        apps = newApps
        notifyDataSetChanged()
    }

    override fun getItemCount(): Int = apps.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): AppViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_app, parent, false)
        return AppViewHolder(view)
    }

    override fun onBindViewHolder(holder: AppViewHolder, position: Int) {
        val app = apps[position]

        if (app.icon != null) {
            holder.icon.setImageDrawable(app.icon)
        } else {
            holder.icon.setImageResource(android.R.drawable.sym_def_app_icon)
        }
        holder.name.text = app.appName
        holder.packageName.text = app.packageName
        holder.systemTag.visibility = if (app.isSystemApp) View.VISIBLE else View.GONE

        // Example: "Matched: Camera (granted), SMS (requested)"
        val matched = app.matchedLabels.joinToString(", ") { label ->
            val state = if (label in app.grantedLabels) "granted" else "requested"
            "$label ($state)"
        }
        holder.matched.text = holder.itemView.context.getString(R.string.matched_format, matched)

        holder.itemView.setOnClickListener { onAppClick(app) }
    }

    class AppViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val icon: ImageView = view.findViewById(R.id.appIcon)
        val name: TextView = view.findViewById(R.id.appName)
        val systemTag: TextView = view.findViewById(R.id.systemTag)
        val packageName: TextView = view.findViewById(R.id.appPackage)
        val matched: TextView = view.findViewById(R.id.appMatched)
    }
}
