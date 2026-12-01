package com.ecotrack.campus.ui.auth

import android.content.Intent
import android.os.Bundle
import android.os.CountDownTimer
import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.ArrayAdapter
import android.widget.EditText
import androidx.activity.OnBackPressedCallback
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import com.ecotrack.campus.R
import com.ecotrack.campus.data.EcoRepository
import com.ecotrack.campus.databinding.ActivityAuthBinding
import com.ecotrack.campus.ui.MainActivity
import com.ecotrack.campus.ui.common.applySystemBarInsets
import com.ecotrack.campus.util.SessionManager
import com.ecotrack.campus.util.Validators
import com.google.android.material.snackbar.Snackbar
import kotlin.random.Random

/**
 * Sign up / log in with a mobile number and a 4-digit OTP.
 *
 * Review 1: the OTP is generated on the device and shown in a Snackbar, because the SMS
 * gateway (Firebase Phone Auth) is planned for Review 2. Everything else (validation,
 * duplicate account checks, session handling) works as it will in the final app.
 */
class AuthActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAuthBinding
    private lateinit var repository: EcoRepository
    private lateinit var session: SessionManager

    private val handler = Handler(Looper.getMainLooper())
    private var resendTimer: CountDownTimer? = null
    private var otpSnackbar: Snackbar? = null

    private var isLoginMode = false
    private var expectedOtp: String? = null
    private val otpBoxes: List<EditText> by lazy {
        listOf(binding.otp1, binding.otp2, binding.otp3, binding.otp4)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        binding = ActivityAuthBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.authRoot.applySystemBarInsets()

        repository = EcoRepository(this)
        session = SessionManager(this)

        setUpDropdowns()
        setUpModeToggle()
        setUpPhoneStep()
        setUpOtpStep()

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

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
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
        binding.resendButton.setOnClickListener { sendOtp() }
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

        setSending(true)
        // Simulates the round trip to the auth server.
        handler.postDelayed({
            setSending(false)
            val existing = repository.findUserByPhone(phone)
            when {
                !isLoginMode && existing != null -> {
                    setLoginMode(login = true, clearError = false)
                    showError(getString(R.string.error_account_exists))
                }
                isLoginMode && existing == null -> showError(getString(R.string.error_no_account))
                else -> showOtpStep(phone)
            }
        }, 800)
    }

    private fun setSending(sending: Boolean) {
        binding.sendOtpButton.isEnabled = !sending
        binding.sendOtpButton.text = if (sending) "" else getString(R.string.send_otp)
        binding.sendProgress.isVisible = sending
    }

    // ---------------- Step 2: OTP ----------------

    private fun showOtpStep(phone: String) {
        binding.phoneStep.isVisible = false
        binding.otpStep.isVisible = true
        binding.modeToggle.isEnabled = false
        binding.otpSentTo.text = getString(R.string.otp_sent_to, phone)
        otpBoxes.forEach { it.text.clear() }
        otpBoxes.first().requestFocus()
        sendOtp()
    }

    private fun showPhoneStep() {
        resendTimer?.cancel()
        otpSnackbar?.dismiss()
        expectedOtp = null
        binding.otpStep.isVisible = false
        binding.otpError.isVisible = false
        binding.phoneStep.isVisible = true
        binding.modeToggle.isEnabled = true
    }

    private fun sendOtp() {
        val otp = Random.nextInt(1000, 10000).toString()
        expectedOtp = otp
        // Stays on screen until the code is filled in or the user leaves this step.
        otpSnackbar?.dismiss()
        otpSnackbar = Snackbar.make(binding.root, getString(R.string.demo_otp_message, otp), Snackbar.LENGTH_INDEFINITE)
            .setAction(R.string.autofill) { fillOtp(otp) }
            .also { it.show() }
        startResendTimer()
    }

    private fun fillOtp(otp: String) {
        otp.forEachIndexed { i, c -> otpBoxes[i].setText(c.toString()) }
        otpBoxes.last().setSelection(1)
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

        binding.verifyButton.isEnabled = false
        binding.verifyButton.text = ""
        binding.verifyProgress.isVisible = true

        handler.postDelayed({
            binding.verifyProgress.isVisible = false
            binding.verifyButton.setText(R.string.verify_continue)
            if (entered != expectedOtp) {
                binding.verifyButton.isEnabled = true
                binding.otpError.isVisible = true
                otpBoxes.forEach { it.text.clear() }
                otpBoxes.first().requestFocus()
                return@postDelayed
            }
            completeAuth()
        }, 700)
    }

    private fun completeAuth() {
        otpSnackbar?.dismiss()
        val phone = binding.phoneInput.text.toString().trim()
        val userId = if (isLoginMode) {
            repository.findUserByPhone(phone)?.id ?: return showError(getString(R.string.error_no_account))
        } else {
            val department = "${binding.branchInput.text}, ${binding.yearInput.text}"
            repository.createUser(binding.nameInput.text.toString(), phone, department)
        }
        session.login(userId)
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }

    // ---------------- Errors ----------------

    private fun showError(message: String) {
        binding.errorBanner.text = message
        binding.errorBanner.visibility = View.VISIBLE
        binding.errorBanner.announceForAccessibility(message)
    }

    private fun hideError() {
        binding.errorBanner.visibility = View.GONE
    }
}
