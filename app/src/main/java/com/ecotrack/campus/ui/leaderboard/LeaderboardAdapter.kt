package com.ecotrack.campus.ui.leaderboard

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.ecotrack.campus.R
import com.ecotrack.campus.databinding.ItemLeaderboardBinding
import com.ecotrack.campus.model.LeaderboardEntry
import com.ecotrack.campus.ui.common.colorList
import com.ecotrack.campus.ui.common.initialsOf

class LeaderboardAdapter :
    ListAdapter<LeaderboardEntry, LeaderboardAdapter.ViewHolder>(Diff) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        ViewHolder(ItemLeaderboardBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: ViewHolder, position: Int) = holder.bind(getItem(position))

    class ViewHolder(private val b: ItemLeaderboardBinding) : RecyclerView.ViewHolder(b.root) {
        fun bind(entry: LeaderboardEntry) = bindLeaderboardRow(b, entry)
    }

    private object Diff : DiffUtil.ItemCallback<LeaderboardEntry>() {
        override fun areItemsTheSame(old: LeaderboardEntry, new: LeaderboardEntry) =
            old.isCurrentUser == new.isCurrentUser && old.name == new.name && old.department == new.department

        override fun areContentsTheSame(old: LeaderboardEntry, new: LeaderboardEntry) =
            old.rank == new.rank && old.points == new.points
    }
}

fun bindLeaderboardRow(b: ItemLeaderboardBinding, entry: LeaderboardEntry) {
    val ctx = b.root.context
    b.rank.text = if (entry.rank > 0) {
        ctx.getString(R.string.number, entry.rank)
    } else {
        ctx.getString(R.string.rank_outside_top)
    }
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
