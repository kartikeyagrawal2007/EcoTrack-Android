package com.ecotrack.campus.ui.proof

import android.content.ActivityNotFoundException
import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Color
import android.location.Location
import android.os.Build
import androidx.core.content.ContextCompat
import com.ecotrack.campus.util.ProofChecks
import com.ecotrack.campus.util.ProofMeta
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.label.ImageLabeling
import com.google.mlkit.vision.label.defaults.ImageLabelerOptions
import android.content.Context.CONNECTIVITY_SERVICE
import android.content.DialogInterface
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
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
import com.google.firebase.firestore.FirebaseFirestoreException
import java.io.File
import java.io.IOException
import java.util.concurrent.Executors

/**
 * Bottom sheet where the student attaches a photo as proof (camera or gallery), compresses it
 * under 150 KB (max 200 KB) at <= 640 px, and saves completion + proof + points atomically.
 */
class ProofUploadSheet : BottomSheetDialogFragment() {

    private var _binding: SheetProofUploadBinding? = null
    private val binding get() = _binding!!

    private lateinit var repository: EcoRepository
    private var challenge: Challenge? = null
    private var firebaseUid: String? = null

    /** Compressed local photo currently attached (deleted once uploaded or cancelled). */
    private var proofPath: String? = null
    /** File the camera app is writing into. */
    private var pendingCameraPath: String? = null
    private var capturedAt = 0L
    private var location: Location? = null
    private var labels: List<String> = emptyList()
    private var photoHash = ""
    private var submitted = false
    private var retryState = false

    private val ioExecutor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())

    private val locationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { launchCamera() }

    private val takePhoto = registerForActivityResult(ActivityResultContracts.TakePicture()) { saved ->
        val path = pendingCameraPath ?: return@registerForActivityResult
        pendingCameraPath = null
        if (saved && File(path).length() > 0) {
            capturedAt = System.currentTimeMillis()
            fetchLocation()
            compressAndAttach(path)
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
        firebaseUid = SessionManager(requireContext()).firebaseUid
        proofPath = savedInstanceState?.getString(STATE_PROOF)
        pendingCameraPath = savedInstanceState?.getString(STATE_CAMERA)

        val args = requireArguments()
        val id = args.getString(ARG_CHALLENGE_ID).orEmpty()
        val title = args.getString(ARG_CHALLENGE_TITLE).orEmpty()
        val desc = args.getString(ARG_CHALLENGE_DESC).orEmpty()
        val category = args.getString(ARG_CHALLENGE_CATEGORY).orEmpty()
        val points = args.getInt(ARG_CHALLENGE_POINTS, 0)
        if (id.isEmpty() || title.isEmpty()) return dismiss()

        val ch = Challenge(id, title, desc, category, points)
        challenge = ch

        binding.challengeTitle.text = ch.title
        binding.instructions.text = getString(R.string.proof_instructions, ch.points)

        binding.closeButton.setOnClickListener { dismiss() }
        // Camera only: proofs must be taken live so time and place can be recorded.
        binding.choosePhotoButton.isVisible = false
        binding.takePhotoButton.setOnClickListener { onTakePhotoClicked() }
        binding.submitButton.setOnClickListener { submit() }

        proofPath?.let { showPreview(it) }
    }

    private fun hasLocationPermission() = ContextCompat.checkSelfPermission(
        requireContext(), Manifest.permission.ACCESS_FINE_LOCATION
    ) == PackageManager.PERMISSION_GRANTED

    private fun onTakePhotoClicked() {
        if (hasLocationPermission()) launchCamera()
        else locationPermission.launch(Manifest.permission.ACCESS_FINE_LOCATION)
    }

    /** Reads the current position when the photo is taken. Without it the proof is flagged. */
    @SuppressLint("MissingPermission")
    private fun fetchLocation() {
        location = null
        if (!hasLocationPermission()) return
        LocationServices.getFusedLocationProviderClient(requireContext())
            .getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)
            .addOnSuccessListener { location = it }
    }

    /** Computes the duplicate-check hash and on-device image labels for faculty review flags. */
    private fun analyze(path: String) {
        labels = emptyList()
        photoHash = ""
        ioExecutor.execute {
            val bmp = ImageUtils.decodeSampled(path, 320, 320) ?: return@execute
            val small = Bitmap.createScaledBitmap(bmp, 9, 8, true)
            val gray = IntArray(72) { i ->
                val c = small.getPixel(i % 9, i / 9)
                (Color.red(c) * 30 + Color.green(c) * 59 + Color.blue(c) * 11) / 100
            }
            val hash = ProofChecks.dHash(gray)
            mainHandler.post { photoHash = hash }
            ImageLabeling.getClient(ImageLabelerOptions.Builder().setConfidenceThreshold(0.6f).build())
                .process(InputImage.fromBitmap(bmp, 0))
                .addOnSuccessListener { result -> labels = result.map { it.text } }
        }
    }

    private fun buildMeta(ch: Challenge): Map<String, Any> {
        val loc = location
        val mock = loc != null && if (Build.VERSION.SDK_INT >= 31) loc.isMock
        else @Suppress("DEPRECATION") loc.isFromMockProvider
        val version = try {
            requireContext().packageManager.getPackageInfo(requireContext().packageName, 0).versionName
        } catch (e: PackageManager.NameNotFoundException) { "" }
        return ProofMeta.toMap(
            loc != null, loc?.latitude ?: 0.0, loc?.longitude ?: 0.0, loc?.accuracy ?: 0f, mock,
            capturedAt, ch.id, labels, photoHash, Build.MODEL, version
        )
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

    private fun compressAndAttach(rawPath: String) {
        setPhotoButtonsEnabled(false)
        binding.submitError.isVisible = false
        ioExecutor.execute {
            try {
                ImageUtils.compressProofToFile(rawPath)
                mainHandler.post {
                    if (!isAdded || _binding == null) {
                        File(rawPath).delete()
                        return@post
                    }
                    setPhotoButtonsEnabled(true)
                    attachPhoto(rawPath)
                }
            } catch (e: IOException) {
                File(rawPath).delete()
                mainHandler.post {
                    if (!isAdded || _binding == null) return@post
                    setPhotoButtonsEnabled(true)
                    showPhotoError(e)
                }
            }
        }
    }

    private fun showPhotoError(e: IOException) {
        val msg = if (e.message?.contains("200 KB") == true) {
            R.string.photo_too_large
        } else {
            R.string.photo_save_failed
        }
        binding.submitError.setText(msg)
        binding.submitError.isVisible = true
    }

    private fun setPhotoButtonsEnabled(enabled: Boolean) {
        binding.takePhotoButton.isEnabled = enabled
    }

    private fun attachPhoto(path: String) {
        // Replacing a photo: remove the old unsubmitted file.
        proofPath?.takeIf { it != path }?.let { File(it).delete() }
        proofPath = path
        retryState = false
        binding.submitError.isVisible = false
        binding.submitButton.setText(R.string.submit_proof)
        showPreview(path)
        analyze(path)
    }

    private fun showPreview(path: String) {
        val bitmap = ImageUtils.decodeSampled(path, 800, 600) ?: return
        binding.preview.setImageBitmap(bitmap)
        binding.preview.isVisible = true
        binding.placeholder.isVisible = false
        binding.submitButton.isEnabled = true
    }

    private fun submit() {
        val ch = challenge ?: return
        val path = proofPath ?: return
        val uid = firebaseUid ?: return

        if (!isNetworkAvailable()) {
            showSubmitError(R.string.error_no_network)
            return
        }

        binding.submitError.isVisible = false
        setSubmitting(true)

        ioExecutor.execute {
            val bytes = try {
                ImageUtils.readFileBytes(path)
            } catch (e: IOException) {
                mainHandler.post {
                    if (!isAdded || _binding == null) return@post
                    setSubmitting(false)
                    val msg = if (e.message?.contains("200 KB") == true) {
                        R.string.photo_too_large
                    } else {
                        R.string.photo_save_failed
                    }
                    showSubmitError(msg)
                }
                return@execute
            }

            mainHandler.post {
                if (!isAdded || _binding == null) return@post
                repository.completeChallenge(uid, ch, bytes, buildMeta(ch), object : EcoRepository.Callback<Boolean> {
                    override fun onSuccess(saved: Boolean) {
                        if (!isAdded || _binding == null) return
                        setSubmitting(false)
                        File(path).delete()
                        if (!saved) {
                            Toast.makeText(
                                requireContext(), R.string.already_completed, Toast.LENGTH_SHORT
                            ).show()
                            dismiss()
                            return
                        }
                        submitted = true
                        setFragmentResult(RESULT_KEY, bundleOf(RESULT_POINTS to ch.points))
                        dismiss()
                    }

                    override fun onError(e: Exception) {
                        if (!isAdded || _binding == null) return
                        setSubmitting(false)
                        val errorRes = when {
                            e is FirebaseFirestoreException &&
                                e.code == FirebaseFirestoreException.Code.UNAVAILABLE ->
                                R.string.error_no_network
                            e is IllegalArgumentException ||
                                (e is FirebaseFirestoreException &&
                                    e.code == FirebaseFirestoreException.Code.INVALID_ARGUMENT) ->
                                R.string.photo_too_large
                            else -> R.string.submit_failed
                        }
                        showSubmitError(errorRes)
                    }
                })
            }
        }
    }

    private fun showSubmitError(messageRes: Int) {
        retryState = true
        binding.submitError.setText(messageRes)
        binding.submitError.isVisible = true
        binding.submitButton.setText(R.string.retry)
        binding.submitButton.isEnabled = proofPath != null
    }

    private fun setSubmitting(submitting: Boolean) {
        isCancelable = !submitting
        binding.submitProgress.isVisible = submitting
        binding.submitButton.text = when {
            submitting -> ""
            retryState -> getString(R.string.retry)
            else -> getString(R.string.submit_proof)
        }
        binding.submitButton.isEnabled = !submitting && proofPath != null
        binding.takePhotoButton.isEnabled = !submitting
        binding.choosePhotoButton.isEnabled = !submitting
        binding.closeButton.isEnabled = !submitting
    }

    private fun isNetworkAvailable(): Boolean {
        val cm = requireContext().getSystemService(CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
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

    override fun onDestroy() {
        ioExecutor.shutdownNow()
        super.onDestroy()
    }

    companion object {
        const val TAG = "proof_upload"
        const val RESULT_KEY = "proof_submitted"
        const val RESULT_POINTS = "points"
        private const val ARG_CHALLENGE_ID = "challenge_id"
        private const val ARG_CHALLENGE_TITLE = "challenge_title"
        private const val ARG_CHALLENGE_DESC = "challenge_desc"
        private const val ARG_CHALLENGE_CATEGORY = "challenge_category"
        private const val ARG_CHALLENGE_POINTS = "challenge_points"
        private const val STATE_PROOF = "proof_path"
        private const val STATE_CAMERA = "camera_path"

        fun newInstance(challenge: Challenge) = ProofUploadSheet().apply {
            arguments = bundleOf(
                ARG_CHALLENGE_ID to challenge.id,
                ARG_CHALLENGE_TITLE to challenge.title,
                ARG_CHALLENGE_DESC to challenge.description,
                ARG_CHALLENGE_CATEGORY to challenge.category,
                ARG_CHALLENGE_POINTS to challenge.points,
            )
        }
    }
}
