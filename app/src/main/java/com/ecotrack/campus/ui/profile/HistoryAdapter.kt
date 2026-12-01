package com.ecotrack.campus.ui.profile

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.ecotrack.campus.R
import com.ecotrack.campus.databinding.ItemHistoryBinding
import com.ecotrack.campus.model.Completion
import com.ecotrack.campus.util.ImageUtils
import java.time.LocalDate
import java.time.format.DateTimeFormatter

class HistoryAdapter(private val items: List<Completion>) :
    RecyclerView.Adapter<HistoryAdapter.ViewHolder>() {

    private val dateFormat = DateTimeFormatter.ofPattern("d MMM yyyy")

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        ViewHolder(ItemHistoryBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun getItemCount() = items.size

    override fun onBindViewHolder(holder: ViewHolder, position: Int) = holder.bind(items[position])

    inner class ViewHolder(private val b: ItemHistoryBinding) : RecyclerView.ViewHolder(b.root) {
        fun bind(item: Completion) {
            val ctx = b.root.context
            b.title.text = item.challengeTitle
            val date = LocalDate.parse(item.completedOn).format(dateFormat)
            b.date.text = ctx.getString(R.string.history_meta, item.category, date)
            b.points.text = ctx.getString(R.string.points_plus, item.points)

            val px = (56 * ctx.resources.displayMetrics.density).toInt()
            val bitmap = ImageUtils.decodeSampled(item.proofPath, px, px)
            if (bitmap != null) {
                b.proofThumb.setImageBitmap(bitmap)
                b.proofThumb.setPadding(0, 0, 0, 0)
            } else {
                b.proofThumb.setImageResource(R.drawable.ic_image)
                val pad = px / 4
                b.proofThumb.setPadding(pad, pad, pad, pad)
            }
            b.proofThumb.contentDescription = ctx.getString(R.string.proof_thumb_desc, item.challengeTitle)
        }
    }
}
