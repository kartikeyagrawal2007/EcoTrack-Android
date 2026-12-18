package com.ecotrack.campus.ui.leaderboard

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import com.ecotrack.campus.R
import com.ecotrack.campus.data.EcoRepository
import com.ecotrack.campus.databinding.FragmentLeaderboardBinding
import com.ecotrack.campus.model.LeaderboardResult
import com.ecotrack.campus.util.SessionManager
import com.google.firebase.firestore.ListenerRegistration

class LeaderboardFragment : Fragment() {

    private var _binding: FragmentLeaderboardBinding? = null
    private val binding get() = _binding!!

    private lateinit var repository: EcoRepository
    private var firebaseUid: String? = null
    private val adapter = LeaderboardAdapter()
    private var listenerRegistration: ListenerRegistration? = null
    private var hasLoadedOnce = false

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentLeaderboardBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        repository = EcoRepository(requireContext())
        firebaseUid = SessionManager(requireContext()).firebaseUid
        binding.leaderboardList.adapter = adapter
        binding.retryLeaderboardButton.setOnClickListener { startListening() }
    }

    override fun onStart() {
        super.onStart()
        startListening()
    }

    override fun onStop() {
        super.onStop()
        stopListening()
    }

    private fun startListening() {
        stopListening()
        if (!hasLoadedOnce) {
            showState(loading = true, error = false, empty = false)
        }
        listenerRegistration = repository.observeLeaderboard(
            firebaseUid,
            object : EcoRepository.Callback<LeaderboardResult> {
                override fun onSuccess(result: LeaderboardResult) {
                    if (_binding == null || !isAdded) return
                    hasLoadedOnce = true
                    bindResult(result)
                }

                override fun onError(e: Exception) {
                    if (_binding == null || !isAdded) return
                    if (!hasLoadedOnce) {
                        showState(loading = false, error = true, empty = false)
                    }
                }
            },
        )
    }

    private fun stopListening() {
        listenerRegistration?.remove()
        listenerRegistration = null
    }

    private fun bindResult(result: LeaderboardResult) {
        val entries = result.topEntries
        if (entries.isEmpty()) {
            showState(loading = false, error = false, empty = true)
            binding.yourRank.isVisible = false
            binding.outsideTopContainer.isVisible = false
            return
        }

        showState(loading = false, error = false, empty = false)
        adapter.submitList(entries)

        val me = result.currentUserEntry
        if (result.isInTopList && me != null) {
            binding.outsideTopContainer.isVisible = false
            binding.yourRank.isVisible = true
            binding.yourRank.text = if (entries.size < EcoRepository.LEADERBOARD_LIMIT) {
                getString(R.string.your_rank, me.rank, entries.size)
            } else {
                getString(R.string.your_rank_short, me.rank)
            }
        } else if (me != null) {
            binding.outsideTopContainer.isVisible = true
            bindLeaderboardRow(binding.outsideTopRow, me)
            binding.yourRank.isVisible = true
            binding.yourRank.text = if (me.rank > 0) {
                getString(R.string.not_in_top_20_rank, me.rank)
            } else {
                getString(R.string.not_in_top_20)
            }
        } else {
            binding.outsideTopContainer.isVisible = false
            binding.yourRank.isVisible = false
        }
    }

    private fun showState(loading: Boolean, error: Boolean, empty: Boolean) {
        binding.leaderboardLoading.isVisible = loading
        binding.leaderboardError.isVisible = error
        binding.leaderboardEmpty.isVisible = empty
        binding.leaderboardList.isVisible = !loading && !error && !empty
    }

    override fun onDestroyView() {
        stopListening()
        super.onDestroyView()
        _binding = null
    }
}
