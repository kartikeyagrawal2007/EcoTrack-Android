package com.ecotrack.campus.ui.profile

import com.ecotrack.campus.ui.admin.ReviewActivity
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.ConcatAdapter
import androidx.recyclerview.widget.RecyclerView
import com.ecotrack.campus.R
import com.ecotrack.campus.data.EcoRepository
import com.ecotrack.campus.databinding.FragmentProfileBinding
import com.ecotrack.campus.databinding.ItemProfileFooterBinding
import com.ecotrack.campus.databinding.ItemProfileHeaderBinding
import com.ecotrack.campus.model.Completion
import com.ecotrack.campus.model.User
import com.ecotrack.campus.ui.auth.AuthActivity
import com.ecotrack.campus.ui.common.initialsOf
import com.ecotrack.campus.util.CompletionUtils
import com.ecotrack.campus.util.SessionManager
import com.ecotrack.campus.util.UserUtils
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.firebase.auth.FirebaseAuth
import java.time.LocalDate

class ProfileFragment : Fragment() {

    private var _binding: FragmentProfileBinding? = null
    private val binding get() = _binding!!

    private lateinit var session: SessionManager
    private lateinit var repository: EcoRepository
    private lateinit var headerAdapter: ProfileHeaderAdapter
    private lateinit var historyAdapter: HistoryAdapter
    private lateinit var footerAdapter: ProfileFooterAdapter
    private var hasLoadedOnce = false
    private var loadGeneration = 0

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentProfileBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        session = SessionManager(requireContext())
        repository = EcoRepository(requireContext())

        headerAdapter = ProfileHeaderAdapter(onRetry = ::loadProfileData)
        historyAdapter = HistoryAdapter(repository)
        footerAdapter = ProfileFooterAdapter(
            onLogout = ::confirmLogout,
            onReview = { startActivity(Intent(requireContext(), ReviewActivity::class.java)) },
        )
        // Faculty accounts carry an "admin" claim and get the proof review screen.
        FirebaseAuth.getInstance().currentUser?.getIdToken(false)?.addOnSuccessListener { token ->
            if (token.claims["admin"] == true) footerAdapter.showReview()
        }
        binding.profileRecycler.adapter = ConcatAdapter(headerAdapter, historyAdapter, footerAdapter)

        val uid = session.firebaseUid
        val localFallback = repository.getUser(session.userId)
        if (UserUtils.matchesFirebaseUid(localFallback, uid) && localFallback != null) {
            headerAdapter.updateUser(localFallback)
        }
    }

    override fun onResume() {
        super.onResume()
        loadProfileData()
    }

    private fun loadProfileData() {
        val uid = session.firebaseUid
        if (uid.isNullOrEmpty()) {
            headerAdapter.updateState(loading = false, error = true)
            historyAdapter.submitList(emptyList())
            return
        }

        if (!hasLoadedOnce) {
            headerAdapter.updateState(loading = true, error = false)
        }

        val generation = ++loadGeneration
        var remoteUser: User? = null
        var history: List<Completion>? = null
        var failed = false

        fun finishIfReady() {
            if (_binding == null || !isAdded || generation != loadGeneration || failed) return
            val user = remoteUser ?: return
            val items = history ?: return
            hasLoadedOnce = true
            if (user.id > 0 && user.id != session.userId) {
                session.login(uid, user.id)
            }
            headerAdapter.updateUser(user)
            headerAdapter.updateStats(
                points = user.points,
                done = items.size,
                streak = CompletionUtils.streak(items, LocalDate.now()),
                emptyHistory = items.isEmpty(),
            )
            headerAdapter.updateState(loading = false, error = false)
            historyAdapter.submitList(items)
        }

        fun onFailure() {
            if (_binding == null || !isAdded || generation != loadGeneration || failed) return
            failed = true
            if (!hasLoadedOnce) {
                headerAdapter.updateState(loading = false, error = true)
            }
        }

        repository.getUser(uid, object : EcoRepository.Callback<User?> {
            override fun onSuccess(result: User?) {
                if (result == null) {
                    onFailure()
                    return
                }
                remoteUser = result
                finishIfReady()
            }

            override fun onError(e: Exception) = onFailure()
        })

        repository.getHistory(uid, object : EcoRepository.Callback<List<Completion>> {
            override fun onSuccess(result: List<Completion>) {
                history = result
                finishIfReady()
            }

            override fun onError(e: Exception) = onFailure()
        })
    }

    private fun confirmLogout() {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.log_out_confirm_title)
            .setMessage(R.string.log_out_confirm_body)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.log_out) { _, _ ->
                FirebaseAuth.getInstance().signOut()
                session.logout()
                startActivity(Intent(requireContext(), AuthActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
            }
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private class ProfileHeaderAdapter(
        private val onRetry: () -> Unit,
    ) : RecyclerView.Adapter<ProfileHeaderAdapter.VH>() {

        private var user: User? = null
        private var points: Int = 0
        private var done: Int = 0
        private var streak: Int = 0
        private var emptyHistory: Boolean = false
        private var loading: Boolean = false
        private var error: Boolean = false

        fun updateUser(user: User) {
            this.user = user
            notifyItemChanged(0)
        }

        fun updateStats(points: Int, done: Int, streak: Int, emptyHistory: Boolean) {
            this.points = points
            this.done = done
            this.streak = streak
            this.emptyHistory = emptyHistory
            notifyItemChanged(0)
        }

        fun updateState(loading: Boolean, error: Boolean) {
            this.loading = loading
            this.error = error
            notifyItemChanged(0)
        }

        override fun getItemCount() = 1

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
            VH(ItemProfileHeaderBinding.inflate(LayoutInflater.from(parent.context), parent, false))

        override fun onBindViewHolder(holder: VH, position: Int) {
            val b = holder.b
            val ctx = b.root.context
            user?.let { u ->
                b.avatar.text = initialsOf(u.name)
                b.name.text = u.name
                b.department.text = u.department
                b.phone.text = if (u.phone.length >= 10) {
                    ctx.getString(R.string.phone_display, u.phone.take(5), u.phone.drop(5))
                } else {
                    u.phone
                }
            }
            b.profileLoading.isVisible = loading
            b.profileError.isVisible = error
            b.profileContent.isVisible = !loading && !error
            b.statPoints.text = ctx.getString(R.string.number, points)
            b.statDone.text = ctx.getString(R.string.number, done)
            b.statStreak.text = ctx.getString(R.string.number, streak)
            b.historyEmpty.isVisible = emptyHistory
            b.retryProfileButton.setOnClickListener { onRetry() }
        }

        class VH(val b: ItemProfileHeaderBinding) : RecyclerView.ViewHolder(b.root)
    }

    private class ProfileFooterAdapter(
        private val onLogout: () -> Unit,
        private val onReview: () -> Unit,
    ) : RecyclerView.Adapter<ProfileFooterAdapter.VH>() {

        private var reviewVisible = false

        fun showReview() {
            reviewVisible = true
            notifyItemChanged(0)
        }

        override fun getItemCount() = 1

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
            VH(ItemProfileFooterBinding.inflate(LayoutInflater.from(parent.context), parent, false))

        override fun onBindViewHolder(holder: VH, position: Int) {
            holder.b.logoutButton.setOnClickListener { onLogout() }
            holder.b.reviewButton.isVisible = reviewVisible
            holder.b.reviewButton.setOnClickListener { onReview() }
        }

        class VH(val b: ItemProfileFooterBinding) : RecyclerView.ViewHolder(b.root)
    }
}
