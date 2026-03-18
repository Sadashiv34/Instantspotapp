package com.example.instantspot.fragments

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import com.example.instantspot.AuthActivity
import com.example.instantspot.R
import com.example.instantspot.databinding.FragmentSignUpBinding
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.DatabaseReference
import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.view.animation.AccelerateDecelerateInterpolator

class SignUpFragment : Fragment() {

    private var _binding: FragmentSignUpBinding? = null
    private val binding get() = _binding!!
    private lateinit var auth: FirebaseAuth
    private lateinit var firestore: FirebaseFirestore
    private lateinit var database: DatabaseReference

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentSignUpBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        auth = FirebaseAuth.getInstance()
        firestore = FirebaseFirestore.getInstance()
        database = FirebaseDatabase.getInstance().reference


        binding.btnSignUp.setOnClickListener {
            val name = binding.etName.text.toString().trim()
            val email = binding.etEmail.text.toString().trim()
            val password = binding.etPassword.text.toString().trim()

            if (name.isEmpty() || email.isEmpty() || password.isEmpty()) {
                Toast.makeText(requireContext(), "Fill all fields", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            binding.btnSignUp.isEnabled = false
            binding.btnSignUp.text = "VERIFYING..."

            // Check if user already exists using a key-based lookup (no index required)
            val sanitizedEmail = email.replace(".", "_").replace("@", "_")
            database.child("emails").child(sanitizedEmail).get().addOnSuccessListener { snapshot ->
                if (snapshot.exists()) {
                    binding.btnSignUp.isEnabled = true
                    binding.btnSignUp.text = "SIGN UP"
                    Toast.makeText(requireContext(), "The email address is already in use by another account.", Toast.LENGTH_LONG).show()
                } else {
                    binding.btnSignUp.text = "CREATING ACCOUNT..."
                    auth.createUserWithEmailAndPassword(email, password)
                        .addOnSuccessListener { result ->
                            val user = result.user
                            val data = hashMapOf(
                                "name" to name,
                                "email" to email,
                                "uid" to user?.uid
                            )
                            
                            user?.uid?.let { uid ->
                                // Save to Firestore
                                firestore.collection("users").document(uid).set(data)
                                
                                // Save to Realtime Database (User Profile)
                                database.child("users").child(uid).setValue(data)
                                
                                // Save email mapping for future lookups
                                database.child("emails").child(sanitizedEmail).setValue(uid)
                                    .addOnSuccessListener {
                                        showSuccessGlitch()
                                    }
                                    .addOnFailureListener {
                                        binding.btnSignUp.isEnabled = true
                                        binding.btnSignUp.text = "SIGN UP"
                                        Toast.makeText(requireContext(), "DB Error: ${it.message}", Toast.LENGTH_LONG).show()
                                    }
                            }
                        }
                        .addOnFailureListener {
                            binding.btnSignUp.isEnabled = true
                            binding.btnSignUp.text = "SIGN UP"
                            Toast.makeText(requireContext(), "Auth Fail: ${it.message}", Toast.LENGTH_LONG).show()
                        }
                }
            }.addOnFailureListener {
                binding.btnSignUp.isEnabled = true
                binding.btnSignUp.text = "SIGN UP"
                Toast.makeText(requireContext(), "Check Error: ${it.message}", Toast.LENGTH_LONG).show()
            }
        }

        binding.tvSignInLink.setOnClickListener {
            (requireActivity() as AuthActivity).showSignIn()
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
            binding.tilName,
            binding.tilEmail,
            binding.tilPassword,
            binding.btnSignUp,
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
