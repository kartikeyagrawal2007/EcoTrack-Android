package com.ecotrack.campus.ui

import android.annotation.SuppressLint
import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.ecotrack.campus.data.EcoRepository
import com.ecotrack.campus.ui.auth.AuthActivity
import com.ecotrack.campus.util.SessionManager
import com.ecotrack.campus.util.UserUtils
import com.google.firebase.auth.FirebaseAuth

/** Shows the AndroidX splash screen, then routes to login or straight into the app. */
@SuppressLint("CustomSplashScreen") // only routes; the visual splash is the AndroidX SplashScreen API
class SplashActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)

        val session = SessionManager(this)
        val authUid = FirebaseAuth.getInstance().currentUser?.uid
        val localUser = if (session.isLoggedIn) EcoRepository(this).getUser(session.userId) else null
        val sessionValid = session.isLoggedIn &&
            authUid != null &&
            authUid == session.firebaseUid &&
            UserUtils.matchesFirebaseUid(localUser, authUid)

        if (!sessionValid) {
            FirebaseAuth.getInstance().signOut()
            session.logout()
        }

        val next = if (sessionValid) MainActivity::class.java else AuthActivity::class.java
        startActivity(Intent(this, next))
        finish()
    }
}
