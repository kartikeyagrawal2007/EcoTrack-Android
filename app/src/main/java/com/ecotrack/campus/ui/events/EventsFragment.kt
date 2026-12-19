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
import com.google.firebase.firestore.ListenerRegistration

class EventsFragment : Fragment() {

    private var _binding: FragmentEventsBinding? = null
    private val binding get() = _binding!!

    private lateinit var repository: EcoRepository
    private var firebaseUid: String? = null
    private val adapter = EventAdapter(onRsvp = ::toggleRsvp)
    private var listenerRegistration: ListenerRegistration? = null
    private var hasLoadedOnce = false

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentEventsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        repository = EcoRepository(requireContext())
        firebaseUid = SessionManager(requireContext()).firebaseUid
        binding.eventList.adapter = adapter
        binding.retryEventsButton.setOnClickListener { startListening() }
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
        listenerRegistration = repository.observeUpcomingEvents(
            firebaseUid,
            object : EcoRepository.Callback<List<CampusEvent>> {
                override fun onSuccess(events: List<CampusEvent>) {
                    if (_binding == null || !isAdded) return
                    hasLoadedOnce = true
                    adapter.submitList(events)
                    showState(loading = false, error = false, empty = events.isEmpty())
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

    private fun toggleRsvp(event: CampusEvent) {
        val uid = firebaseUid ?: return
        adapter.setPending(event.id, true)
        repository.toggleRsvp(uid, event.id, object : EcoRepository.Callback<Boolean> {
            override fun onSuccess(going: Boolean) {
                if (_binding == null || !isAdded) return
                adapter.setPending(event.id, false)
                val message = getString(
                    if (going) R.string.rsvp_added else R.string.rsvp_removed,
                    event.title,
                )
                showAnchoredSnackbar(message)
            }

            override fun onError(e: Exception) {
                if (_binding == null || !isAdded) return
                adapter.setPending(event.id, false)
                showAnchoredSnackbar(getString(R.string.rsvp_failed))
            }
        })
    }

    private fun showAnchoredSnackbar(message: String) {
        Snackbar.make(binding.root, message, Snackbar.LENGTH_SHORT)
            .setAnchorView(requireActivity().findViewById<View>(R.id.bottomNav))
            .show()
    }

    private fun showState(loading: Boolean, error: Boolean, empty: Boolean) {
        binding.eventsLoading.isVisible = loading
        binding.eventsError.isVisible = error
        binding.emptyText.isVisible = empty
        binding.eventList.isVisible = !loading && !error && !empty
    }

    override fun onDestroyView() {
        stopListening()
        super.onDestroyView()
        _binding = null
    }
}
