package com.ecotrack.campus.ui.admin

import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import com.ecotrack.campus.R
import com.ecotrack.campus.data.EcoRepository
import com.ecotrack.campus.data.ReviewRepository
import com.ecotrack.campus.databinding.ActivityReviewBinding
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import java.text.DateFormat

/** Faculty screen: shows one pending proof at a time with its time, place and automatic checks. */
class ReviewActivity : AppCompatActivity() {

    private lateinit var binding: ActivityReviewBinding
    private val repo = ReviewRepository()
    private var current: ReviewRepository.Pending? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        binding = ActivityReviewBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.approveButton.setOnClickListener { submit(true) }
        binding.rejectButton.setOnClickListener { submit(false) }
        loadNext()
    }

    private fun loadNext() {
        binding.content.isVisible = false
        binding.emptyText.isVisible = false
        binding.reasonInput.setText("")
        repo.next(object : EcoRepository.Callback<ReviewRepository.Pending?> {
            override fun onSuccess(result: ReviewRepository.Pending?) {
                current = result
                if (result == null) binding.emptyText.isVisible = true else show(result)
            }

            override fun onError(e: Exception) = toast(R.string.review_failed)
        })
    }

    private fun show(p: ReviewRepository.Pending) {
        val d = p.data
        val hasLoc = d["hasLocation"] == true
        val captured = (d["capturedAt"] as? Timestamp)?.toDate()
        val fmt = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
        fun flag(ok: Boolean, good: String, bad: String) = if (ok) "OK: $good" else "FLAG: $bad"
        binding.details.text = listOf(
            "${p.userName} · ${d["challengeId"]} · ${d["points"]} pts · ${d["date"]}",
            "Taken: ${captured?.let(fmt::format) ?: "unknown"}",
            "Device: ${d["deviceModel"]}  App: ${d["appVersion"]}",
            if (hasLoc) "Location: %.5f, %.5f (±%.0f m)".format(
                d["lat"] as Double, d["lng"] as Double, d["accuracyM"] as Double
            ) else "Location: not available",
            flag(hasLoc && d["inGeofence"] == true, "inside campus", "not confirmed on campus"),
            flag(d["mock"] != true, "real location", "mock location used"),
            flag(d["labelMatch"] == true, "photo matches challenge", "photo may not match challenge"),
            flag(d["duplicate"] != true, "not seen before", "same photo used before"),
            "Labels: ${(d["labels"] as? List<*>)?.joinToString() ?: ""}",
        ).joinToString("\n")
        p.image?.let {
            binding.photo.setImageBitmap(BitmapFactory.decodeByteArray(it, 0, it.size))
        } ?: binding.photo.setImageDrawable(null)
        binding.mapButton.isVisible = hasLoc
        binding.mapButton.setOnClickListener {
            val uri = Uri.parse("geo:0,0?q=${d["lat"]},${d["lng"]}(Proof)")
            startActivity(Intent(Intent.ACTION_VIEW, uri))
        }
        binding.content.isVisible = true
    }

    private fun submit(approve: Boolean) {
        val p = current ?: return
        val reason = binding.reasonInput.text.toString().trim()
        if (!approve && reason.isEmpty()) return toast(R.string.review_need_reason)
        val admin = FirebaseAuth.getInstance().currentUser?.uid ?: return
        binding.approveButton.isEnabled = false
        binding.rejectButton.isEnabled = false
        repo.review(p.id, approve, reason, admin, object : EcoRepository.Callback<Boolean> {
            override fun onSuccess(result: Boolean) {
                binding.approveButton.isEnabled = true
                binding.rejectButton.isEnabled = true
                loadNext()
            }

            override fun onError(e: Exception) {
                binding.approveButton.isEnabled = true
                binding.rejectButton.isEnabled = true
                toast(R.string.review_failed)
            }
        })
    }

    private fun toast(res: Int) = Toast.makeText(this, res, Toast.LENGTH_LONG).show()
}
