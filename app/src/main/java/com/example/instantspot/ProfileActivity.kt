package com.example.instantspot

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.bumptech.glide.Glide
import com.example.instantspot.databinding.ActivityProfileBinding
import com.example.instantspot.view.KineticBottomNav
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import android.animation.ObjectAnimator
import android.animation.ValueAnimator

class ProfileActivity : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth
    private lateinit var storage: FirebaseStorage
    private lateinit var firestore: FirebaseFirestore
    private lateinit var kineticNav: KineticBottomNav
    
    private val pickImageLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        uri?.let { uploadImageToFirebase(it) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_profile)

        auth = FirebaseAuth.getInstance()
        storage = FirebaseStorage.getInstance()
        firestore = FirebaseFirestore.getInstance()
        
        setupUI()
        setupBottomNav()
    }

    private fun setupUI() {
        val tvName = findViewById<TextView>(R.id.tvProfileName)
        val tvEmail = findViewById<TextView>(R.id.tvProfileEmail)
        val btnLogout = findViewById<View>(R.id.btnLogout)
        val ivAvatar = findViewById<ImageView>(R.id.ivProfileAvatar)
        val btnUpload = findViewById<View>(R.id.btnUploadPhoto)

        val user = auth.currentUser
        if (user != null) {
            tvEmail.text = user.email
            firestore.collection("users").document(user.uid).get()
                .addOnSuccessListener { doc ->
                    tvName.text = doc.getString("name") ?: "EXPLORER"
                    val photoUrl = doc.getString("photoUrl")
                    if (!photoUrl.isNullOrEmpty()) {
                        Glide.with(this)
                            .load(photoUrl)
                            .circleCrop()
                            .into(ivAvatar)
                    }
                }
        }

        btnUpload.setOnClickListener {
            pickImageLauncher.launch("image/*")
        }

        btnLogout.setOnClickListener {
            auth.signOut()
            val intent = Intent(this, MainActivity::class.java)
            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            startActivity(intent)
            finish()
        }
    }

    private fun uploadImageToFirebase(imageUri: Uri) {
        val user = auth.currentUser ?: return
        val storageRef = storage.reference.child("profile_photos/${user.uid}.jpg")
        
        Toast.makeText(this, "Uploading photo...", Toast.LENGTH_SHORT).show()
        
        storageRef.putFile(imageUri)
            .addOnSuccessListener { taskSnapshot ->
                // Use the reference from the snapshot to get the download URL
                taskSnapshot.metadata?.reference?.downloadUrl?.addOnSuccessListener { uri ->
                    val photoUrl = uri.toString()
                    updateUserProfilePhoto(photoUrl)
                } ?: run {
                    // Fallback to original reference if snapshot metadata is missing
                    storageRef.downloadUrl.addOnSuccessListener { uri ->
                        val photoUrl = uri.toString()
                        updateUserProfilePhoto(photoUrl)
                    }
                }
            }
            .addOnFailureListener {
                Toast.makeText(this, "Upload failed: ${it.message}", Toast.LENGTH_SHORT).show()
            }
    }

    private fun updateUserProfilePhoto(url: String) {
        val user = auth.currentUser ?: return
        val ivAvatar = findViewById<ImageView>(R.id.ivProfileAvatar)
        
        firestore.collection("users").document(user.uid)
            .update("photoUrl", url)
            .addOnSuccessListener {
                Glide.with(this).load(url).circleCrop().into(ivAvatar)
                Toast.makeText(this, "Profile photo updated!", Toast.LENGTH_SHORT).show()
            }
            .addOnFailureListener {
                Toast.makeText(this, "Failed to update profile: ${it.message}", Toast.LENGTH_SHORT).show()
            }
    }

    private fun setupBottomNav() {
        val navInclude = findViewById<View>(R.id.navBarInclude)
        
        val items = mapOf(
            "home" to KineticBottomNav.NavItemViews(
                navInclude.findViewById<FrameLayout>(R.id.navHome),
                navInclude.findViewById<LinearLayout>(R.id.containerHome),
                navInclude.findViewById<ImageView>(R.id.iconHome),
                navInclude.findViewById<TextView>(R.id.textHome)
            ),
            "leaderboard" to KineticBottomNav.NavItemViews(
                navInclude.findViewById<FrameLayout>(R.id.navLeaderboard),
                navInclude.findViewById<LinearLayout>(R.id.containerLeaderboard),
                navInclude.findViewById<ImageView>(R.id.iconLeaderboard),
                navInclude.findViewById<TextView>(R.id.textLeaderboard)
            ),
            "profile" to KineticBottomNav.NavItemViews(
                navInclude.findViewById<FrameLayout>(R.id.navProfile),
                navInclude.findViewById<LinearLayout>(R.id.containerProfile),
                navInclude.findViewById<ImageView>(R.id.iconProfile),
                navInclude.findViewById<TextView>(R.id.textProfile)
            )
        )

        kineticNav = KineticBottomNav(
            this,
            navInclude.findViewById<View>(R.id.navActivePill),
            navInclude.findViewById<View>(R.id.navActiveNeonLine),
            navInclude.findViewById<View>(R.id.navHapticPulse),
            navInclude.findViewById<View>(R.id.navAmbientGlow),
            items
        )

        // Set Active State (Profile)
        kineticNav.selectTab("profile", animate = false)

        items["home"]?.root?.setOnClickListener {
            val intent = Intent(this, MainActivity::class.java)
            intent.flags = Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
            startActivity(intent)
            overridePendingTransition(0, 0)
        }

        items["leaderboard"]?.root?.setOnClickListener {
            val intent = Intent(this, LeaderboardActivity::class.java)
            intent.flags = Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
            startActivity(intent)
            overridePendingTransition(0, 0)
        }
    }
}
