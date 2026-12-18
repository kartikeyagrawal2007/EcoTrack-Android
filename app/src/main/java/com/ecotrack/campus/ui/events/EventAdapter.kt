package com.ecotrack.campus.ui.events

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.ecotrack.campus.R
import com.ecotrack.campus.databinding.ItemEventBinding
import com.ecotrack.campus.model.CampusEvent
import com.ecotrack.campus.ui.common.colorList
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class EventAdapter(
    private val onRsvp: (CampusEvent) -> Unit,
) : ListAdapter<CampusEvent, EventAdapter.ViewHolder>(Diff) {

    private val monthFormat = SimpleDateFormat("MMM", Locale.getDefault())
    private val dayFormat = SimpleDateFormat("dd", Locale.getDefault())
    private val timeFormat = SimpleDateFormat("EEE, h:mm a", Locale.getDefault())
    private val pendingIds = HashSet<String>()

    fun setPending(eventId: String, pending: Boolean) {
        val changed = if (pending) pendingIds.add(eventId) else pendingIds.remove(eventId)
        if (!changed) return
        val index = currentList.indexOfFirst { it.id == eventId }
        if (index >= 0) notifyItemChanged(index)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        ViewHolder(ItemEventBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: ViewHolder, position: Int) = holder.bind(getItem(position))

    inner class ViewHolder(private val b: ItemEventBinding) : RecyclerView.ViewHolder(b.root) {
        fun bind(event: CampusEvent) {
            val ctx = b.root.context
            val date = Date(event.startsAtMillis)
            b.month.text = monthFormat.format(date)
            b.day.text = dayFormat.format(date)
            b.title.text = event.title
            b.description.text = event.description
            b.location.text = event.location
            b.time.text = timeFormat.format(date)
            b.attendees.text = ctx.getString(R.string.attendees_count, event.attendees)

            b.rsvpButton.isEnabled = !pendingIds.contains(event.id)
            if (event.isGoing) {
                b.rsvpButton.setText(R.string.going)
                b.rsvpButton.setIconResource(R.drawable.ic_check)
                b.rsvpButton.backgroundTintList = ctx.colorList(R.color.green_50)
                b.rsvpButton.setTextColor(ctx.colorList(R.color.green_700))
                b.rsvpButton.iconTint = ctx.colorList(R.color.green_700)
            } else {
                b.rsvpButton.setText(R.string.count_me_in)
                b.rsvpButton.icon = null
                b.rsvpButton.backgroundTintList = ctx.colorList(R.color.green_700)
                b.rsvpButton.setTextColor(ctx.colorList(R.color.white))
            }
            b.rsvpButton.setOnClickListener { onRsvp(event) }
        }
    }

    private object Diff : DiffUtil.ItemCallback<CampusEvent>() {
        override fun areItemsTheSame(old: CampusEvent, new: CampusEvent) = old.id == new.id
        override fun areContentsTheSame(old: CampusEvent, new: CampusEvent) =
            old.isGoing == new.isGoing &&
                old.attendees == new.attendees &&
                old.title == new.title &&
                old.description == new.description &&
                old.location == new.location &&
                old.startsAtMillis == new.startsAtMillis
    }
}
