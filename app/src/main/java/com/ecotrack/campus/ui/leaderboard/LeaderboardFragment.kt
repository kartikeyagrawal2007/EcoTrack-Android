package com.ecotrack.campus.ui.leaderboard

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import com.ecotrack.campus.R
import com.ecotrack.campus.data.EcoRepository
import com.ecotrack.campus.databinding.FragmentLeaderboardBinding
import com.ecotrack.campus.util.SessionManager

class LeaderboardFragment : Fragment() {

    private var _binding: FragmentLeaderboardBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentLeaderboardBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val userId = SessionManager(requireContext()).userId
        val entries = EcoRepository(requireContext()).getLeaderboard(userId)
        binding.leaderboardList.adapter = LeaderboardAdapter(entries)

        val me = entries.firstOrNull { it.isCurrentUser }
        if (me != null) {
            binding.yourRank.text = getString(R.string.your_rank, me.rank, entries.size)
            // Scroll so the user's own row is visible when they are far down the list.
            binding.leaderboardList.scrollToPosition(entries.indexOf(me))
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
