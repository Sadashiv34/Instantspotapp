package com.example.instantspot

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.example.instantspot.fragments.SignInFragment
import com.example.instantspot.fragments.SignUpFragment

class AuthActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_auth)

        val flow = intent.getStringExtra("FLOW") ?: "signin"
        if (savedInstanceState == null) {
            if (flow == "signup") {
                showSignUp()
            } else {
                showSignIn()
            }
        }
    }

    fun showSignIn() {
        supportFragmentManager.beginTransaction()
            .setCustomAnimations(android.R.anim.fade_in, android.R.anim.fade_out)
            .replace(R.id.authFragmentContainer, SignInFragment())
            .commit()
    }

    fun showSignUp() {
        supportFragmentManager.beginTransaction()
            .setCustomAnimations(android.R.anim.fade_in, android.R.anim.fade_out)
            .replace(R.id.authFragmentContainer, SignUpFragment())
            .commit()
    }
}
