package com.ecotrack.campus.ui.profile

import android.graphics.Bitmap
import android.util.LruCache
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.ecotrack.campus.R
import com.ecotrack.campus.data.EcoRepository
import com.ecotrack.campus.databinding.ItemHistoryBinding
import com.ecotrack.campus.model.Completion
import com.ecotrack.campus.util.CompletionUtils
import com.ecotrack.campus.util.ImageUtils
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * Displays completion history and lazily fetches {@code proofs/{id}} thumbnails only for
 * bound visible rows, backed by a small in-memory LRU cache.
 */
class HistoryAdapter(
    private val repository: EcoRepository,
) : ListAdapter<Completion, HistoryAdapter.ViewHolder>(Diff) {

    private val dateFormat = DateTimeFormatter.ofPattern("d MMM yyyy")
    private val thumbnailCache = LruCache<String, Bitmap>(MAX_CACHED_THUMBS)
    private val inFlight = HashSet<String>()
    private val missingProofs = HashSet<String>()

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        ViewHolder(ItemHistoryBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: ViewHolder, position: Int) = holder.bind(getItem(position))

    override fun onViewRecycled(holder: ViewHolder) {
        super.onViewRecycled(holder)
        holder.clear()
    }

    inner class ViewHolder(private val b: ItemHistoryBinding) : RecyclerView.ViewHolder(b.root) {
        fun bind(item: Completion) {
            val ctx = b.root.context
            b.title.text = item.challengeTitle
            val statusText = when (item.status) {
                "pending" -> " · Pending review"
                "rejected" -> " · Rejected"
                else -> ""
            }
            val date = LocalDate.parse(item.completedOn).format(dateFormat) + statusText
            b.date.text = ctx.getString(R.string.history_meta, item.category, date)
            b.points.text = ctx.getString(R.string.points_plus, item.points)
            b.proofThumb.contentDescription = ctx.getString(R.string.proof_thumb_desc, item.challengeTitle)

            val px = (56 * ctx.resources.displayMetrics.density).toInt()
            val proofId = CompletionUtils.extractProofId(item.proofPath)

            if (proofId != null) {
                b.proofThumb.tag = proofId
                val cached = thumbnailCache.get(proofId)
                if (cached != null) {
                    showBitmap(cached)
                    return
                }
                showPlaceholder(px)
                if (!missingProofs.contains(proofId) && inFlight.add(proofId)) {
                    repository.getProofBytes(proofId, object : EcoRepository.Callback<ByteArray?> {
                        override fun onSuccess(bytes: ByteArray?) {
                            inFlight.remove(proofId)
                            if (bytes == null || bytes.isEmpty()) {
                                missingProofs.add(proofId)
                                return
                            }
                            val bitmap = ImageUtils.decodeSampledBytes(bytes, px, px)
                            if (bitmap == null) {
                                missingProofs.add(proofId)
                                return
                            }
                            thumbnailCache.put(proofId, bitmap)
                            if (b.proofThumb.tag == proofId) {
                                showBitmap(bitmap)
                            } else {
                                notifyMatchingItem(proofId)
                            }
                        }

                        override fun onError(e: Exception) {
                            inFlight.remove(proofId)
                        }
                    })
                }
                return
            }

            // Legacy local-file fallback for completions recorded before Step 4.
            b.proofThumb.tag = null
            val localKey = item.proofPath
            val cachedLocal = localKey?.let { thumbnailCache.get(it) }
            val bitmap = cachedLocal ?: ImageUtils.decodeSampled(localKey, px, px)?.also {
                if (localKey != null) thumbnailCache.put(localKey, it)
            }
            if (bitmap != null) {
                showBitmap(bitmap)
            } else {
                showPlaceholder(px)
            }
        }

        fun clear() {
            b.proofThumb.tag = null
        }

        private fun showBitmap(bitmap: Bitmap) {
            b.proofThumb.setImageBitmap(bitmap)
            b.proofThumb.setPadding(0, 0, 0, 0)
        }

        private fun showPlaceholder(px: Int) {
            b.proofThumb.setImageResource(R.drawable.ic_image)
            val pad = px / 4
            b.proofThumb.setPadding(pad, pad, pad, pad)
        }
    }

    private fun notifyMatchingItem(proofId: String) {
        val idx = currentList.indexOfFirst { CompletionUtils.extractProofId(it.proofPath) == proofId }
        if (idx >= 0) notifyItemChanged(idx)
    }

    private object Diff : DiffUtil.ItemCallback<Completion>() {
        override fun areItemsTheSame(old: Completion, new: Completion) =
            old.challengeId == new.challengeId && old.completedOn == new.completedOn

        override fun areContentsTheSame(old: Completion, new: Completion) =
            old.proofPath == new.proofPath && old.points == new.points && old.status == new.status &&
                old.challengeTitle == new.challengeTitle
    }

    companion object {
        private const val MAX_CACHED_THUMBS = 20
    }
}
