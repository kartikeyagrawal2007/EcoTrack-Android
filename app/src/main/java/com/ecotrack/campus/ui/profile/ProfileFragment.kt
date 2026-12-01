package com.ecotrack.campus.ui.profile

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import com.ecotrack.campus.R
import com.ecotrack.campus.data.EcoRepository
import com.ecotrack.campus.databinding.FragmentProfileBinding
import com.ecotrack.campus.ui.auth.AuthActivity
import com.ecotrack.campus.ui.common.initialsOf
import com.ecotrack.campus.util.SessionManager
import com.google.android.material.dialog.MaterialAlertDialogBuilder

class ProfileFragment : Fragment() {

    private var _binding: FragmentProfileBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentProfileBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val session = SessionManager(requireContext())
        val repository = EcoRepository(requireContext())
        val userId = session.userId
        val user = repository.getUser(userId) ?: return

        binding.avatar.text = initialsOf(user.name)
        binding.name.text = user.name
        binding.department.text = user.department
        binding.phone.text = getString(R.string.phone_display, user.phone.take(5), user.phone.drop(5))

        binding.statPoints.text = getString(R.string.number, repository.getTotalPoints(userId))
        binding.statDone.text = getString(R.string.number, repository.getCompletedCount(userId))
        binding.statStreak.text = getString(R.string.number, repository.getCurrentStreak(userId))

        val history = repository.getHistory(userId)
        binding.historyList.adapter = HistoryAdapter(history)
        binding.historyEmpty.isVisible = history.isEmpty()

        binding.logoutButton.setOnClickListener {
            MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.log_out_confirm_title)
                .setMessage(R.string.log_out_confirm_body)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.log_out) { _, _ ->
                    session.logout()
                    startActivity(Intent(requireContext(), AuthActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
                }
                .show()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
