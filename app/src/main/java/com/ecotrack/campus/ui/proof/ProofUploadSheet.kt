package com.ecotrack.campus.ui.proof

import android.content.ActivityNotFoundException
import android.content.DialogInterface
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.FileProvider
import androidx.core.os.bundleOf
import androidx.core.view.isVisible
import androidx.fragment.app.setFragmentResult
import com.ecotrack.campus.R
import com.ecotrack.campus.data.EcoRepository
import com.ecotrack.campus.databinding.SheetProofUploadBinding
import com.ecotrack.campus.model.Challenge
import com.ecotrack.campus.util.ImageUtils
import com.ecotrack.campus.util.SessionManager
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import java.io.File
import java.io.IOException

/**
 * Bottom sheet where the student attaches a photo as proof, either from the camera or the gallery.
 * The photo is copied into private app storage and linked to the completion record.
 */
class ProofUploadSheet : BottomSheetDialogFragment() {

    private var _binding: SheetProofUploadBinding? = null
    private val binding get() = _binding!!

    private lateinit var repository: EcoRepository
    private var challenge: Challenge? = null
    private var userId: Long = -1

    /** Photo currently attached (not yet submitted). */
    private var proofPath: String? = null
    /** File the camera app is writing into. */
    private var pendingCameraPath: String? = null
    private var submitted = false

    private val pickPhoto = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri == null) return@registerForActivityResult
        try {
            val file = ImageUtils.copyToProofs(requireContext(), uri)
            attachPhoto(file.absolutePath)
        } catch (e: IOException) {
            Toast.makeText(requireContext(), R.string.photo_save_failed, Toast.LENGTH_SHORT).show()
        }
    }

    private val takePhoto = registerForActivityResult(ActivityResultContracts.TakePicture()) { saved ->
        val path = pendingCameraPath ?: return@registerForActivityResult
        pendingCameraPath = null
        if (saved && File(path).length() > 0) {
            attachPhoto(path)
        } else {
            File(path).delete()
        }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = SheetProofUploadBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        repository = EcoRepository(requireContext())
        userId = SessionManager(requireContext()).userId
        proofPath = savedInstanceState?.getString(STATE_PROOF)
        pendingCameraPath = savedInstanceState?.getString(STATE_CAMERA)

        val challengeId = requireArguments().getString(ARG_CHALLENGE_ID).orEmpty()
        challenge = repository.getChallenge(userId, challengeId)
        val ch = challenge ?: return dismiss()

        binding.challengeTitle.text = ch.title
        binding.instructions.text = getString(R.string.proof_instructions, ch.points)

        binding.closeButton.setOnClickListener { dismiss() }
        binding.choosePhotoButton.setOnClickListener {
            pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }
        binding.takePhotoButton.setOnClickListener { launchCamera() }
        binding.submitButton.setOnClickListener { submit() }

        proofPath?.let { showPreview(it) }
    }

    private fun launchCamera() {
        val file = ImageUtils.newProofFile(requireContext())
        val uri = FileProvider.getUriForFile(
            requireContext(), "${requireContext().packageName}.fileprovider", file
        )
        pendingCameraPath = file.absolutePath
        try {
            takePhoto.launch(uri)
        } catch (e: ActivityNotFoundException) {
            pendingCameraPath = null
            Toast.makeText(requireContext(), R.string.no_camera_app, Toast.LENGTH_LONG).show()
        }
    }

    private fun attachPhoto(path: String) {
        // Replacing a photo: remove the old unsubmitted file.
        proofPath?.takeIf { it != path }?.let { File(it).delete() }
        proofPath = path
        showPreview(path)
    }

    private fun showPreview(path: String) {
        val bitmap = ImageUtils.decodeSampled(path, 800, 600) ?: return
        binding.preview.setImageBitmap(bitmap)
        binding.preview.isVisible = true
        binding.placeholder.isVisible = false
        binding.submitButton.isEnabled = true
        binding.choosePhotoButton.setText(R.string.replace_photo)
    }

    private fun submit() {
        val ch = challenge ?: return
        val path = proofPath ?: return
        val saved = repository.completeChallenge(userId, ch, path)
        if (!saved) {
            Toast.makeText(requireContext(), R.string.already_completed, Toast.LENGTH_SHORT).show()
            dismiss()
            return
        }
        submitted = true
        setFragmentResult(RESULT_KEY, bundleOf(RESULT_POINTS to ch.points))
        dismiss()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(STATE_PROOF, proofPath)
        outState.putString(STATE_CAMERA, pendingCameraPath)
    }

    override fun onDismiss(dialog: DialogInterface) {
        super.onDismiss(dialog)
        // Don't leave orphaned photos behind if the sheet is closed without submitting.
        if (!submitted && activity?.isChangingConfigurations != true) {
            proofPath?.let { File(it).delete() }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        const val TAG = "proof_upload"
        const val RESULT_KEY = "proof_submitted"
        const val RESULT_POINTS = "points"
        private const val ARG_CHALLENGE_ID = "challenge_id"
        private const val STATE_PROOF = "proof_path"
        private const val STATE_CAMERA = "camera_path"

        fun newInstance(challengeId: String) = ProofUploadSheet().apply {
            arguments = bundleOf(ARG_CHALLENGE_ID to challengeId)
        }
    }
}
