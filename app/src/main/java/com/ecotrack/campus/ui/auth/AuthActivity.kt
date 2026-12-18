package com.ecotrack.campus.ui.auth

import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Bundle
import android.os.CountDownTimer
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.os.BundleCompat
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import com.ecotrack.campus.R
import com.ecotrack.campus.data.EcoRepository
import com.ecotrack.campus.databinding.ActivityAuthBinding
import com.ecotrack.campus.model.User
import com.ecotrack.campus.ui.MainActivity
import com.ecotrack.campus.ui.common.applySystemBarInsets
import com.ecotrack.campus.util.SessionManager
import com.ecotrack.campus.util.Validators
import com.google.firebase.FirebaseException
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.PhoneAuthProvider
import java.util.concurrent.TimeUnit

/**
 * Sign up / log in with a mobile number and a 6-digit OTP via Firebase Phone Authentication.
 */
class AuthActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAuthBinding
    private lateinit var repository: EcoRepository
    private lateinit var session: SessionManager
    private lateinit var auth: FirebaseAuth

    private var resendTimer: CountDownTimer? = null
    private var isLoginMode = false
    private var verificationId: String? = null
    private var resendToken: PhoneAuthProvider.ForceResendingToken? = null
    private var pendingPhone: String = ""
    private var isResendRequest = false

    private val otpBoxes: List<EditText> by lazy {
        listOf(binding.otp1, binding.otp2, binding.otp3, binding.otp4, binding.otp5, binding.otp6)
    }

    private val phoneCallbacks = object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
        override fun onVerificationCompleted(credential: PhoneAuthCredential) {
            if (isFinishing || isDestroyed) return
            setSending(false)
            credential.smsCode?.takeIf { it.length == OTP_LENGTH }?.let { code ->
                code.forEachIndexed { index, ch -> otpBoxes[index].setText(ch.toString()) }
            }
            if (binding.otpStep.isVisible) {
                setVerifying(true)
            } else {
                setSending(true)
            }
            signInWithPhoneCredential(credential)
        }

        override fun onVerificationFailed(e: FirebaseException) {
            if (isFinishing || isDestroyed) return
            setSending(false)
            setVerifying(false)
            if (isResendRequest) {
                binding.resendButton.isEnabled = true
            }
            when (e) {
                is FirebaseNetworkException -> showError(getString(R.string.error_no_network))
                is FirebaseAuthInvalidCredentialsException -> {
                    val msg = getString(R.string.error_invalid_phone_firebase)
                    if (binding.phoneStep.isVisible) binding.phoneLayout.error = msg
                    showError(msg)
                }
                is FirebaseTooManyRequestsException -> showError(getString(R.string.error_too_many_requests))
                else -> showError(e.localizedMessage ?: getString(R.string.error_auth_generic))
            }
        }

        override fun onCodeSent(
            verificationId: String,
            token: PhoneAuthProvider.ForceResendingToken,
        ) {
            if (isFinishing || isDestroyed) return
            this@AuthActivity.verificationId = verificationId
            this@AuthActivity.resendToken = token
            setSending(false)
            hideError()
            showOtpStep(pendingPhone)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        binding = ActivityAuthBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.authRoot.applySystemBarInsets()

        repository = EcoRepository(this)
        session = SessionManager(this)
        auth = FirebaseAuth.getInstance()

        setUpDropdowns()
        setUpModeToggle()
        setUpPhoneStep()
        setUpOtpStep()

        if (savedInstanceState != null) {
            isLoginMode = savedInstanceState.getBoolean(STATE_LOGIN_MODE, false)
            verificationId = savedInstanceState.getString(STATE_VERIFICATION_ID)
            resendToken = BundleCompat.getParcelable(
                savedInstanceState,
                STATE_RESEND_TOKEN,
                PhoneAuthProvider.ForceResendingToken::class.java,
            )
            pendingPhone = savedInstanceState.getString(STATE_PENDING_PHONE, "")
            val onOtpStep = savedInstanceState.getBoolean(STATE_OTP_STEP, false)
            setLoginMode(isLoginMode, clearError = false)
            if (onOtpStep && pendingPhone.isNotEmpty()) {
                showOtpStepUi(pendingPhone, clearBoxes = false)
            }
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (binding.otpStep.isVisible) {
                    showPhoneStep()
                } else {
                    finish()
                }
            }
        })
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(STATE_LOGIN_MODE, isLoginMode)
        outState.putBoolean(STATE_OTP_STEP, binding.otpStep.isVisible)
        outState.putString(STATE_VERIFICATION_ID, verificationId)
        outState.putParcelable(STATE_RESEND_TOKEN, resendToken)
        outState.putString(STATE_PENDING_PHONE, pendingPhone)
    }

    override fun onDestroy() {
        resendTimer?.cancel()
        super.onDestroy()
    }

    // ---------------- Setup ----------------

    private fun setUpDropdowns() {
        val branches = resources.getStringArray(R.array.branches)
        val years = resources.getStringArray(R.array.years)
        binding.branchInput.setAdapter(ArrayAdapter(this, android.R.layout.simple_list_item_1, branches))
        binding.yearInput.setAdapter(ArrayAdapter(this, android.R.layout.simple_list_item_1, years))
        binding.branchInput.setOnItemClickListener { _, _, _, _ -> binding.branchLayout.error = null }
        binding.yearInput.setOnItemClickListener { _, _, _, _ -> binding.yearLayout.error = null }
    }

    private fun setUpModeToggle() {
        binding.modeToggle.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked) return@addOnButtonCheckedListener
            setLoginMode(checkedId == R.id.btnLogIn, clearError = true)
        }
    }

    private fun setLoginMode(login: Boolean, clearError: Boolean) {
        isLoginMode = login
        binding.nameLayout.isVisible = !login
        binding.deptRow.isVisible = !login
        binding.authSubtitle.setText(
            if (login) R.string.auth_subtitle_login else R.string.auth_subtitle_signup
        )
        val target = if (login) R.id.btnLogIn else R.id.btnSignUp
        if (binding.modeToggle.checkedButtonId != target) binding.modeToggle.check(target)
        if (clearError) hideError()
        showPhoneStep()
    }

    private fun setUpPhoneStep() {
        binding.nameInput.doAfterTextChanged { binding.nameLayout.error = null }
        binding.phoneInput.doAfterTextChanged { binding.phoneLayout.error = null }
        binding.phoneInput.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                onSendOtp()
                true
            } else {
                false
            }
        }
        binding.sendOtpButton.setOnClickListener { onSendOtp() }
    }

    private fun setUpOtpStep() {
        otpBoxes.forEachIndexed { index, box ->
            box.doAfterTextChanged { text ->
                binding.otpError.isVisible = false
                if (text?.length == 1 && index < otpBoxes.lastIndex) {
                    otpBoxes[index + 1].requestFocus()
                }
                binding.verifyButton.isEnabled = Validators.isValidOtp(enteredOtp())
            }
            // Backspace on an empty box jumps back to the previous one.
            box.setOnKeyListener { _, keyCode, event ->
                if (keyCode == KeyEvent.KEYCODE_DEL && event.action == KeyEvent.ACTION_DOWN &&
                    box.text.isEmpty() && index > 0
                ) {
                    otpBoxes[index - 1].apply { text.clear(); requestFocus() }
                    true
                } else {
                    false
                }
            }
        }
        binding.verifyButton.setOnClickListener { onVerifyOtp() }
        binding.changeNumberButton.setOnClickListener { showPhoneStep() }
        binding.resendButton.setOnClickListener { onResendOtp() }
    }

    // ---------------- Step 1: details ----------------

    private fun onSendOtp() {
        hideError()
        val phone = binding.phoneInput.text?.toString().orEmpty().trim()
        var valid = true

        if (!isLoginMode) {
            val name = binding.nameInput.text?.toString().orEmpty()
            if (!Validators.isValidName(name)) {
                binding.nameLayout.error = getString(R.string.error_name)
                valid = false
            }
            if (binding.branchInput.text.isNullOrBlank()) {
                binding.branchLayout.error = getString(R.string.error_branch)
                valid = false
            }
            if (binding.yearInput.text.isNullOrBlank()) {
                binding.yearLayout.error = getString(R.string.error_year)
                valid = false
            }
        }
        if (!Validators.isValidIndianMobile(phone)) {
            binding.phoneLayout.error = getString(R.string.error_phone)
            valid = false
        }
        if (!valid) return

        if (!isNetworkAvailable()) {
            showError(getString(R.string.error_no_network))
            return
        }

        requestVerificationCode(phone, isResend = false)
    }

    private fun requestVerificationCode(phone: String, isResend: Boolean) {
        pendingPhone = phone
        isResendRequest = isResend
        if (isResend) {
            binding.resendButton.isEnabled = false
        } else {
            setSending(true)
        }

        val optionsBuilder = PhoneAuthOptions.newBuilder(auth)
            .setPhoneNumber("$COUNTRY_CODE$phone")
            .setTimeout(60L, TimeUnit.SECONDS)
            .setActivity(this)
            .setCallbacks(phoneCallbacks)

        if (isResend) {
            resendToken?.let { optionsBuilder.setForceResendingToken(it) }
        }

        PhoneAuthProvider.verifyPhoneNumber(optionsBuilder.build())
    }

    private fun setSending(sending: Boolean) {
        binding.sendOtpButton.isEnabled = !sending
        binding.sendOtpButton.text = if (sending) "" else getString(R.string.send_otp)
        binding.sendProgress.isVisible = sending
    }

    // ---------------- Step 2: OTP ----------------

    private fun showOtpStep(phone: String) {
        showOtpStepUi(phone, clearBoxes = true)
        startResendTimer()
    }

    private fun showOtpStepUi(phone: String, clearBoxes: Boolean) {
        binding.phoneStep.isVisible = false
        binding.otpStep.isVisible = true
        binding.modeToggle.isEnabled = false
        binding.otpSentTo.text = getString(R.string.otp_sent_to, phone)
        if (clearBoxes) {
            otpBoxes.forEach { it.text.clear() }
            otpBoxes.first().requestFocus()
        }
        binding.verifyButton.isEnabled = Validators.isValidOtp(enteredOtp())
    }

    private fun showPhoneStep() {
        resendTimer?.cancel()
        verificationId = null
        resendToken = null
        isResendRequest = false
        setSending(false)
        setVerifying(false)
        binding.otpStep.isVisible = false
        binding.otpError.isVisible = false
        binding.phoneStep.isVisible = true
        binding.modeToggle.isEnabled = true
    }

    private fun onResendOtp() {
        hideError()
        binding.otpError.isVisible = false
        if (pendingPhone.isEmpty()) return
        if (!isNetworkAvailable()) {
            showError(getString(R.string.error_no_network))
            return
        }
        requestVerificationCode(pendingPhone, isResend = true)
    }

    private fun startResendTimer() {
        resendTimer?.cancel()
        binding.resendButton.isEnabled = false
        resendTimer = object : CountDownTimer(30_000, 1_000) {
            override fun onTick(millisUntilFinished: Long) {
                binding.resendButton.text =
                    getString(R.string.resend_in, (millisUntilFinished / 1000).toInt() + 1)
            }

            override fun onFinish() {
                binding.resendButton.isEnabled = true
                binding.resendButton.setText(R.string.resend_code)
            }
        }.start()
    }

    private fun enteredOtp(): String = otpBoxes.joinToString("") { it.text.toString() }

    private fun onVerifyOtp() {
        val entered = enteredOtp()
        if (!Validators.isValidOtp(entered)) return

        val vid = verificationId
        if (vid.isNullOrEmpty()) {
            showError(getString(R.string.error_auth_generic))
            return
        }

        if (!isNetworkAvailable()) {
            showError(getString(R.string.error_no_network))
            return
        }

        hideError()
        binding.otpError.isVisible = false
        setVerifying(true)

        val credential = PhoneAuthProvider.getCredential(vid, entered)
        signInWithPhoneCredential(credential)
    }

    private fun signInWithPhoneCredential(credential: PhoneAuthCredential) {
        auth.signInWithCredential(credential)
            .addOnSuccessListener { result ->
                if (isFinishing || isDestroyed) return@addOnSuccessListener
                val uid = result.user?.uid
                if (uid.isNullOrEmpty()) {
                    setSending(false)
                    setVerifying(false)
                    showError(getString(R.string.error_auth_generic))
                    return@addOnSuccessListener
                }
                completeAuth(uid)
            }
            .addOnFailureListener { e ->
                if (isFinishing || isDestroyed) return@addOnFailureListener
                setSending(false)
                setVerifying(false)
                when (e) {
                    is FirebaseAuthInvalidCredentialsException -> {
                        binding.otpError.setText(R.string.error_wrong_otp)
                        binding.otpError.isVisible = true
                        otpBoxes.forEach { it.text.clear() }
                        otpBoxes.first().requestFocus()
                    }
                    is FirebaseNetworkException -> showError(getString(R.string.error_no_network))
                    is FirebaseTooManyRequestsException -> showError(getString(R.string.error_too_many_requests))
                    else -> showError(e.localizedMessage ?: getString(R.string.error_auth_generic))
                }
            }
    }

    private fun setVerifying(verifying: Boolean) {
        binding.verifyProgress.isVisible = verifying
        binding.verifyButton.text = if (verifying) "" else getString(R.string.verify_continue)
        binding.verifyButton.isEnabled = !verifying && Validators.isValidOtp(enteredOtp())
    }

    private fun completeAuth(firebaseUid: String) {
        val phone = pendingPhone.ifEmpty { binding.phoneInput.text?.toString().orEmpty().trim() }

        fun finishLogin(user: User, alreadyExisted: Boolean) {
            if (alreadyExisted) {
                Toast.makeText(this, R.string.existing_account_logged_in, Toast.LENGTH_LONG).show()
            }
            session.login(firebaseUid, user.id)
            startActivity(Intent(this, MainActivity::class.java))
            finish()
        }

        fun onFirestoreError(e: Exception) {
            if (isFinishing || isDestroyed) return
            setSending(false)
            setVerifying(false)
            val msg = if (e is FirebaseNetworkException) {
                getString(R.string.error_no_network)
            } else {
                e.localizedMessage ?: getString(R.string.error_auth_generic)
            }
            showError(msg)
        }

        if (isLoginMode) {
            repository.syncSignedInUser(firebaseUid, phone, object : EcoRepository.Callback<User?> {
                override fun onSuccess(user: User?) {
                    if (isFinishing || isDestroyed) return
                    if (user == null) {
                        auth.signOut()
                        session.logout()
                        showPhoneStep()
                        showError(getString(R.string.error_no_account))
                        return
                    }
                    finishLogin(user, alreadyExisted = false)
                }

                override fun onError(e: Exception) = onFirestoreError(e)
            })
        } else {
            val branch = binding.branchInput.text.toString().trim()
            val year = binding.yearInput.text.toString().trim()
            repository.signUpOrLoadExisting(
                firebaseUid,
                binding.nameInput.text.toString(),
                phone,
                branch,
                year,
                object : EcoRepository.Callback<EcoRepository.SignInOutcome> {
                    override fun onSuccess(outcome: EcoRepository.SignInOutcome) {
                        if (isFinishing || isDestroyed) return
                        val user = outcome.user ?: return onFirestoreError(
                            IllegalStateException(getString(R.string.error_auth_generic))
                        )
                        finishLogin(user, outcome.isAlreadyExisted)
                    }

                    override fun onError(e: Exception) = onFirestoreError(e)
                },
            )
        }
    }

    // ---------------- Helpers & Errors ----------------

    private fun isNetworkAvailable(): Boolean {
        val cm = getSystemService(CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun showError(message: String) {
        binding.errorBanner.text = message
        binding.errorBanner.visibility = View.VISIBLE
        binding.errorBanner.announceForAccessibility(message)
    }

    private fun hideError() {
        binding.errorBanner.visibility = View.GONE
    }

    companion object {
        private const val COUNTRY_CODE = "+91"
        private const val OTP_LENGTH = 6
        private const val STATE_LOGIN_MODE = "state_login_mode"
        private const val STATE_OTP_STEP = "state_otp_step"
        private const val STATE_VERIFICATION_ID = "state_verification_id"
        private const val STATE_RESEND_TOKEN = "state_resend_token"
        private const val STATE_PENDING_PHONE = "state_pending_phone"
    }
}
