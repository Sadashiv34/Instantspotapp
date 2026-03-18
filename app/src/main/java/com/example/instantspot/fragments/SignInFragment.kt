package com.example.instantspot.fragments

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import com.example.instantspot.AuthActivity
import com.example.instantspot.R
import com.example.instantspot.databinding.FragmentSignInBinding
import android.view.animation.AccelerateDecelerateInterpolator
import android.animation.ObjectAnimator
import android.animation.AnimatorSet
import android.animation.ValueAnimator
import com.google.firebase.auth.FirebaseAuth

class SignInFragment : Fragment() {

    private var _binding: FragmentSignInBinding? = null
    private val binding get() = _binding!!
    private lateinit var auth: FirebaseAuth

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentSignInBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        auth = FirebaseAuth.getInstance()


        binding.btnSignIn.setOnClickListener {
            val email = binding.etEmail.text.toString().trim()
            val password = binding.etPassword.text.toString().trim()

            if (email.isEmpty() || password.isEmpty()) {
                Toast.makeText(requireContext(), "Fill all fields", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            binding.btnSignIn.isEnabled = false
            binding.btnSignIn.text = "SIGNING IN..."

            auth.signInWithEmailAndPassword(email, password)
                .addOnSuccessListener {
                    showSuccessGlitch()
                }
                .addOnFailureListener {
                    binding.btnSignIn.isEnabled = true
                    binding.btnSignIn.text = "Sign in"
                    Toast.makeText(requireContext(), "Auth Failed: ${it.message}", Toast.LENGTH_LONG).show()
                }
        }

        binding.tvSignUpLink.setOnClickListener {
            (requireActivity() as AuthActivity).showSignUp()
        }

        startSurrealAnimations()
    }

    private fun showSuccessGlitch() {
        binding.successOverlay.visibility = View.VISIBLE
        binding.successOverlay.alpha = 0f
        binding.successOverlay.animate().alpha(1f).duration = 300

        // Glitch Animation (Jitter)
        val jitter = ObjectAnimator.ofFloat(binding.tvAccessGranted, View.TRANSLATION_X, 0f, -5f, 5f, -3f, 3f, 0f).apply {
            duration = 200
            repeatCount = 3
        }
        jitter.start()

        binding.tvAccessGranted.postDelayed({
            if (isAdded) requireActivity().finish()
        }, 1500)
    }

    private fun startSurrealAnimations() {
        // 1. Staggered Waterfall Entry
        val viewsToAnimate = listOf(
            binding.tvWelcome,
            binding.tvSubtitle,
            binding.tilEmail,
            binding.tilPassword,
            binding.btnSignIn,
            binding.llLinks
        )

        val animatorSet = AnimatorSet()
        val animators = viewsToAnimate.mapIndexed { index, view ->
            view.alpha = 0f
            view.translationY = 40f
            
            val alphaAnim = ObjectAnimator.ofFloat(view, View.ALPHA, 1f)
            val transAnim = ObjectAnimator.ofFloat(view, View.TRANSLATION_Y, 0f)
            
            AnimatorSet().apply {
                playTogether(alphaAnim, transAnim)
                startDelay = (index * 100).toLong()
                duration = 600
            }
        }
        animatorSet.playTogether(animators)
        animatorSet.start()

        // 2. Weightless Floating Oscillation (Card)
        ObjectAnimator.ofFloat(binding.authCard, View.TRANSLATION_Y, 0f, -20f, 0f).apply {
            duration = 6000
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.RESTART
            interpolator = AccelerateDecelerateInterpolator()
            start()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
