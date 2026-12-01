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
import com.ecotrack.campus.ui.common.bindCategory
import com.ecotrack.campus.ui.common.initialsOf
import com.ecotrack.campus.ui.proof.ProofUploadSheet
import com.ecotrack.campus.util.SessionManager
import com.google.android.material.dialog.MaterialAlertDialogBuilder

/** Dashboard: greeting, points, today's highlighted challenge and the rest of the daily challenges. */
class HomeFragment : Fragment() {

    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!

    private lateinit var repository: EcoRepository
    private var userId: Long = -1
    private val adapter = ChallengeAdapter(onComplete = ::openProofSheet)

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        repository = EcoRepository(requireContext())
        userId = SessionManager(requireContext()).userId
        binding.challengeList.adapter = adapter

        childFragmentManager.setFragmentResultListener(ProofUploadSheet.RESULT_KEY, viewLifecycleOwner) { _, result ->
            val points = result.getInt(ProofUploadSheet.RESULT_POINTS)
            loadData()
            showSuccess(points)
        }
    }

    override fun onResume() {
        super.onResume()
        loadData() // picks up a new day's challenges if the app was left open overnight
    }

    private fun loadData() {
        val user = repository.getUser(userId) ?: return
        binding.avatar.text = initialsOf(user.name)
        binding.userName.text = user.firstName
        binding.pointsBadge.text = getString(R.string.points_value, repository.getTotalPoints(userId))

        val challenges = repository.getChallenges(userId)
        val featuredIndex = EcoRepository.featuredIndex(challenges.size)
        if (featuredIndex < 0) return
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
        ProofUploadSheet.newInstance(challenge.id).show(childFragmentManager, ProofUploadSheet.TAG)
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
