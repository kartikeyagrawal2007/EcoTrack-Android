package com.ecotrack.campus.ui

import android.annotation.SuppressLint
import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.ecotrack.campus.data.EcoRepository
import com.ecotrack.campus.ui.auth.AuthActivity
import com.ecotrack.campus.util.SessionManager

/** Shows the AndroidX splash screen, then routes to login or straight into the app. */
@SuppressLint("CustomSplashScreen") // only routes; the visual splash is the AndroidX SplashScreen API
class SplashActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)

        val session = SessionManager(this)
        val userExists = session.isLoggedIn && EcoRepository(this).getUser(session.userId) != null
        if (!userExists) session.logout()

        val next = if (userExists) MainActivity::class.java else AuthActivity::class.java
        startActivity(Intent(this, next))
        finish()
    }
}
