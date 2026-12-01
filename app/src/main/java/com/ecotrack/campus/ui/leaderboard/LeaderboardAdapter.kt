package com.ecotrack.campus.ui.leaderboard

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.ecotrack.campus.R
import com.ecotrack.campus.databinding.ItemLeaderboardBinding
import com.ecotrack.campus.model.LeaderboardEntry
import com.ecotrack.campus.ui.common.colorList
import com.ecotrack.campus.ui.common.initialsOf

class LeaderboardAdapter(private val entries: List<LeaderboardEntry>) :
    RecyclerView.Adapter<LeaderboardAdapter.ViewHolder>() {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        ViewHolder(ItemLeaderboardBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun getItemCount() = entries.size

    override fun onBindViewHolder(holder: ViewHolder, position: Int) = holder.bind(entries[position])

    class ViewHolder(private val b: ItemLeaderboardBinding) : RecyclerView.ViewHolder(b.root) {
        fun bind(entry: LeaderboardEntry) {
            val ctx = b.root.context
            b.rank.text = ctx.getString(R.string.number, entry.rank)
            val medal = when (entry.rank) {
                1 -> R.color.medal_gold
                2 -> R.color.medal_silver
                3 -> R.color.medal_bronze
                else -> null
            }
            if (medal != null) {
                b.rank.backgroundTintList = ctx.colorList(medal)
                b.rank.setTextColor(ContextCompat.getColor(ctx, R.color.white))
            } else {
                b.rank.backgroundTintList = ctx.colorList(R.color.slate_100)
                b.rank.setTextColor(ContextCompat.getColor(ctx, R.color.slate_600))
            }

            b.avatar.text = initialsOf(entry.name)
            b.name.text = if (entry.isCurrentUser) ctx.getString(R.string.you_suffix, entry.name) else entry.name
            b.department.text = entry.department
            b.points.text = ctx.getString(R.string.points_value, entry.points)

            if (entry.isCurrentUser) {
                b.rowCard.setCardBackgroundColor(ContextCompat.getColor(ctx, R.color.green_50))
                b.rowCard.strokeColor = ContextCompat.getColor(ctx, R.color.green_500)
                b.rowCard.strokeWidth = (1.5f * ctx.resources.displayMetrics.density).toInt()
            } else {
                b.rowCard.setCardBackgroundColor(ContextCompat.getColor(ctx, R.color.surface))
                b.rowCard.strokeWidth = 0
            }
        }
    }
}
