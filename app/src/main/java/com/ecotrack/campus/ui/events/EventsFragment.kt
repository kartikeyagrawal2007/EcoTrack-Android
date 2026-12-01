package com.ecotrack.campus.ui.events

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import com.ecotrack.campus.R
import com.ecotrack.campus.data.EcoRepository
import com.ecotrack.campus.databinding.FragmentEventsBinding
import com.ecotrack.campus.model.CampusEvent
import com.ecotrack.campus.util.SessionManager
import com.google.android.material.snackbar.Snackbar

class EventsFragment : Fragment() {

    private var _binding: FragmentEventsBinding? = null
    private val binding get() = _binding!!

    private lateinit var repository: EcoRepository
    private var userId: Long = -1
    private val adapter = EventAdapter(onRsvp = ::toggleRsvp)

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentEventsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        repository = EcoRepository(requireContext())
        userId = SessionManager(requireContext()).userId
        binding.eventList.adapter = adapter
        loadEvents()
    }

    private fun loadEvents() {
        val events = repository.getUpcomingEvents(userId)
        adapter.submitList(events)
        binding.emptyText.isVisible = events.isEmpty()
        binding.eventList.isVisible = events.isNotEmpty()
    }

    private fun toggleRsvp(event: CampusEvent) {
        val going = repository.toggleRsvp(userId, event.id)
        loadEvents()
        val message = getString(if (going) R.string.rsvp_added else R.string.rsvp_removed, event.title)
        Snackbar.make(binding.root, message, Snackbar.LENGTH_SHORT)
            .setAnchorView(requireActivity().findViewById<View>(R.id.bottomNav)) // keep the tabs tappable
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
