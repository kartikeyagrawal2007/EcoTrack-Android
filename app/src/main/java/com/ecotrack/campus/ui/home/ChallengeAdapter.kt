package com.ecotrack.campus.ui.home

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.ecotrack.campus.R
import com.ecotrack.campus.databinding.ItemChallengeBinding
import com.ecotrack.campus.model.Challenge
import com.ecotrack.campus.ui.common.bindCategory
import com.ecotrack.campus.ui.common.colorList

class ChallengeAdapter(
    private val onComplete: (Challenge) -> Unit,
) : ListAdapter<Challenge, ChallengeAdapter.ViewHolder>(Diff) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder =
        ViewHolder(ItemChallengeBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: ViewHolder, position: Int) = holder.bind(getItem(position))

    inner class ViewHolder(private val b: ItemChallengeBinding) : RecyclerView.ViewHolder(b.root) {
        fun bind(challenge: Challenge) {
            val ctx = b.root.context
            b.category.bindCategory(challenge.category)
            b.title.text = challenge.title
            b.description.text = challenge.description
            b.points.text = ctx.getString(R.string.points_plus, challenge.points)
            b.completeButton.bindCompleteState(challenge.isCompletedToday)
            b.completeButton.setOnClickListener { onComplete(challenge) }
        }
    }

    private object Diff : DiffUtil.ItemCallback<Challenge>() {
        override fun areItemsTheSame(old: Challenge, new: Challenge) = old.id == new.id
        override fun areContentsTheSame(old: Challenge, new: Challenge) =
            old.isCompletedToday == new.isCompletedToday && old.title == new.title
    }
}

/** "Complete" in brand green, or a calm "Done" with a check once the challenge is finished today. */
fun com.google.android.material.button.MaterialButton.bindCompleteState(
    done: Boolean,
    onDark: Boolean = false,
) {
    val ctx = context
    isEnabled = !done
    if (done) {
        setText(R.string.done)
        setIconResource(R.drawable.ic_check)
        backgroundTintList = ctx.colorList(if (onDark) R.color.green_600 else R.color.green_50)
        val fg = if (onDark) R.color.white else R.color.green_700
        setTextColor(ctx.colorList(fg))
        iconTint = ctx.colorList(fg)
    } else {
        setText(R.string.complete)
        icon = null
        backgroundTintList = ctx.colorList(if (onDark) R.color.white else R.color.green_700)
        setTextColor(ctx.colorList(if (onDark) R.color.green_700 else R.color.white))
    }
}
