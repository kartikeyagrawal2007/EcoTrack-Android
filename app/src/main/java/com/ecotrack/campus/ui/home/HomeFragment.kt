package com.ecotrack.campus.ui.home

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import com.ecotrack.campus.R
import com.ecotrack.campus.data.EcoRepository
import com.ecotrack.campus.databinding.DialogSuccessBinding
import com.ecotrack.campus.databinding.FragmentHomeBinding
import com.ecotrack.campus.model.Challenge
import com.ecotrack.campus.model.User
import com.ecotrack.campus.ui.common.bindCategory
import com.ecotrack.campus.ui.common.initialsOf
import com.ecotrack.campus.ui.proof.ProofUploadSheet
import com.ecotrack.campus.util.SessionManager
import com.ecotrack.campus.util.UserUtils
import com.google.android.material.dialog.MaterialAlertDialogBuilder

/** Dashboard: greeting, points, today's highlighted challenge and the rest of the daily challenges. */
class HomeFragment : Fragment() {

    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!

    private lateinit var session: SessionManager
    private lateinit var repository: EcoRepository
    private val adapter = ChallengeAdapter(onComplete = ::openProofSheet)
    private var hasLoadedOnce = false
    private var loadGeneration = 0

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        session = SessionManager(requireContext())
        repository = EcoRepository(requireContext())
        binding.challengeList.adapter = adapter
        binding.retryChallengesButton.setOnClickListener { loadData() }

        childFragmentManager.setFragmentResultListener(ProofUploadSheet.RESULT_KEY, viewLifecycleOwner) { _, result ->
            val points = result.getInt(ProofUploadSheet.RESULT_POINTS)
            loadData()
            showSuccess(points)
        }
    }

    override fun onResume() {
        super.onResume()
        loadData() // picks up a new day's challenges or console profile/point updates
    }

    private fun loadData() {
        val uid = session.firebaseUid
        if (uid.isNullOrEmpty()) {
            showState(loading = false, error = true)
            return
        }

        // Local row is used only as an immediate fallback while loading, and only if uid matches.
        val localFallback = repository.getUser(session.userId)
        if (UserUtils.matchesFirebaseUid(localFallback, uid) && localFallback != null) {
            binding.avatar.text = initialsOf(localFallback.name)
            binding.userName.text = localFallback.firstName
        }

        if (!hasLoadedOnce) {
            showState(loading = true, error = false)
        }

        val generation = ++loadGeneration
        var remoteUser: User? = null
        var challenges: List<Challenge>? = null
        var failed = false

        fun finishIfReady() {
            if (_binding == null || !isAdded || generation != loadGeneration || failed) return
            val user = remoteUser ?: return
            val list = challenges ?: return
            hasLoadedOnce = true
            if (user.id > 0 && user.id != session.userId) {
                session.login(uid, user.id)
            }
            binding.avatar.text = initialsOf(user.name)
            binding.userName.text = user.firstName
            binding.pointsBadge.text = getString(R.string.points_value, user.points)
            bindChallenges(list)
        }

        fun onFailure() {
            if (_binding == null || !isAdded || generation != loadGeneration || failed) return
            failed = true
            if (!hasLoadedOnce) {
                showState(loading = false, error = true)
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

        repository.getChallenges(uid, object : EcoRepository.Callback<List<Challenge>> {
            override fun onSuccess(result: List<Challenge>) {
                challenges = result
                finishIfReady()
            }

            override fun onError(e: Exception) = onFailure()
        })
    }

    private fun showState(loading: Boolean, error: Boolean) {
        binding.challengesLoading.isVisible = loading
        binding.challengesError.isVisible = error
        binding.challengesContent.isVisible = !loading && !error
    }

    private fun bindChallenges(challenges: List<Challenge>) {
        val featuredIndex = EcoRepository.featuredIndex(challenges.size)
        if (featuredIndex < 0) {
            showState(loading = false, error = true)
            return
        }
        showState(loading = false, error = false)
        val featured = challenges[featuredIndex]
        bindFeatured(featured)
        val others = challenges.filterIndexed { i, _ -> i != featuredIndex }
            .sortedBy { it.isCompletedToday } // open challenges first
        adapter.submitList(others)

        val done = challenges.count { it.isCompletedToday }
        binding.todayProgressText.text = getString(R.string.today_progress, done, challenges.size)
        binding.todayProgress.max = challenges.size
        binding.todayProgress.setProgressCompat(done, true)
        binding.allDoneText.isVisible = done == challenges.size
    }

    private fun bindFeatured(challenge: Challenge) {
        binding.featuredCategory.bindCategory(challenge.category)
        // On the green card the pill stays white-on-translucent regardless of category.
        binding.featuredCategory.setTextColor(requireContext().getColor(R.color.white))
        binding.featuredCategory.backgroundTintList =
            android.content.res.ColorStateList.valueOf(0x33FFFFFF)
        binding.featuredTitle.text = challenge.title
        binding.featuredDescription.text = challenge.description
        binding.featuredPoints.text = getString(R.string.points_plus, challenge.points)
        binding.featuredButton.bindCompleteState(challenge.isCompletedToday, onDark = true)
        binding.featuredButton.setOnClickListener { openProofSheet(challenge) }
    }

    private fun openProofSheet(challenge: Challenge) {
        if (challenge.isCompletedToday) return
        if (childFragmentManager.findFragmentByTag(ProofUploadSheet.TAG) != null) return
        ProofUploadSheet.newInstance(challenge).show(childFragmentManager, ProofUploadSheet.TAG)
    }

    private fun showSuccess(points: Int) {
        val dialogBinding = DialogSuccessBinding.inflate(layoutInflater)
        dialogBinding.successBody.text = getString(R.string.success_body, points)
        dialogBinding.successBadge.apply {
            scaleX = 0.6f
            scaleY = 0.6f
            animate().scaleX(1f).scaleY(1f).setDuration(320).start()
        }
        val dialog = MaterialAlertDialogBuilder(requireContext())
            .setView(dialogBinding.root)
            .show()
        binding.root.postDelayed({ if (dialog.isShowing) dialog.dismiss() }, 2500)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
