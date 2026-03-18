package com.example.instantspot

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.dynamicanimation.animation.SpringAnimation
import androidx.dynamicanimation.animation.SpringForce
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.example.instantspot.view.KineticBottomNav

class LeaderboardActivity : AppCompatActivity() {

    private lateinit var podium1: View
    private lateinit var podium2: View
    private lateinit var podium3: View
    private lateinit var tabContainer: View
    private lateinit var sectorHeader: View
    private lateinit var kineticNav: KineticBottomNav

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_leaderboard)
        
        podium1 = findViewById(R.id.podiumRank1)
        podium2 = findViewById(R.id.podiumRank2)
        podium3 = findViewById(R.id.podiumRank3)
        tabContainer = findViewById(R.id.tabContainer)
        sectorHeader = findViewById(R.id.sectorRankingsHeader)

        setupBottomNav()
        setupLeaderboardList()
        startEntranceSequence()
    }

    private fun startEntranceSequence() {
        // 1. Staggered Tab and Header Entrance
        tabContainer.translationY = 40f
        tabContainer.animate().alpha(1f).translationY(0f).setDuration(500).setStartDelay(200).start()
        
        sectorHeader.alpha = 0f
        sectorHeader.animate().alpha(1f).setDuration(600).setStartDelay(800).start()

        // 2. Spring Physics for Podium
        animateWithSpring(podium2, 400) // Rank 2
        animateWithSpring(podium3, 500) // Rank 3
        animateWithSpring(podium1, 600, -24f) // Rank 1 (elevated)

        // 3. Neon Bar Pulsing
        val neonBar = findViewById<View>(R.id.neonBar)
        ObjectAnimator.ofFloat(neonBar, "scaleY", 1f, 1.4f, 1f).apply {
            duration = 2000
            repeatCount = ValueAnimator.INFINITE
            start()
        }

        // 4. Rank 1 Floating Animations
        val championGlow = findViewById<View>(R.id.championGlow)
        ObjectAnimator.ofFloat(championGlow, "alpha", 0.3f, 0.6f).apply {
            duration = 2000
            repeatMode = ValueAnimator.REVERSE
            repeatCount = ValueAnimator.INFINITE
            start()
        }
        
        val trophy = findViewById<View>(R.id.ivTrophy)
        ObjectAnimator.ofFloat(trophy, "translationY", 0f, 10f, 0f).apply {
            duration = 2000
            repeatCount = ValueAnimator.INFINITE
            start()
        }
    }

    private fun animateWithSpring(view: View, delay: Long, targetY: Float = 0f) {
        view.translationY = 150f
        view.alpha = 0f
        
        Handler(Looper.getMainLooper()).postDelayed({
            view.alpha = 1f
            SpringAnimation(view, SpringAnimation.TRANSLATION_Y, targetY).apply {
                spring.stiffness = SpringForce.STIFFNESS_LOW
                spring.dampingRatio = SpringForce.DAMPING_RATIO_MEDIUM_BOUNCY
                start()
            }
        }, delay)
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

        // Set Active State (Leaderboard)
        kineticNav.selectTab("leaderboard", animate = false)

        items["home"]?.root?.setOnClickListener {
            val intent = Intent(this, MainActivity::class.java)
            intent.flags = Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
            startActivity(intent)
            overridePendingTransition(0, 0)
        }

        items["profile"]?.root?.setOnClickListener {
            val intent = Intent(this, ProfileActivity::class.java)
            intent.flags = Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
            startActivity(intent)
            overridePendingTransition(0, 0)
        }
    }

    private fun setupLeaderboardList() {
        val recycler = findViewById<RecyclerView>(R.id.recyclerLeaderboard)
        recycler.layoutManager = LinearLayoutManager(this)
        
        val mockData = listOf(
            LeaderboardEntry("4", "MIRACLE JANE", "4,000 steps", R.drawable.avatar_placeholder_1),
            LeaderboardEntry("5", "JACOB JONES", "3,000 steps", R.drawable.avatar_placeholder_2),
            LeaderboardEntry("6", "KATHRYN MURPHY", "2,000 steps", R.drawable.avatar_placeholder_3),
            LeaderboardEntry("7", "ROBERT FOX", "1,500 steps", R.drawable.avatar_placeholder_1)
        )
        
        recycler.adapter = LeaderboardAdapter(mockData)
    }

    data class LeaderboardEntry(val rank: String, val name: String, val steps: String, val avatarRes: Int)

    inner class LeaderboardAdapter(private val items: List<LeaderboardEntry>) : 
        RecyclerView.Adapter<LeaderboardAdapter.ViewHolder>() {

        inner class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
            val card = view.findViewById<View>(R.id.itemCard)
            val txtRank = view.findViewById<TextView>(R.id.txtRank)
            val txtName = view.findViewById<TextView>(R.id.txtName)
            val txtSteps = view.findViewById<TextView>(R.id.txtSteps)
            val imgAvatar = view.findViewById<ImageView>(R.id.imgAvatar)
            val activeDot = view.findViewById<View>(R.id.activeDot)
            val shimmer = view.findViewById<View>(R.id.shimmerLayer)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            val view = LayoutInflater.from(parent.context).inflate(R.layout.item_leaderboard, parent, false)
            return ViewHolder(view)
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            val item = items[position]
            holder.txtRank.text = item.rank
            holder.txtName.text = item.name
            holder.txtSteps.text = item.steps
            holder.imgAvatar.setImageResource(item.avatarRes)

            // 1. Entrance Stagger (Waterfall)
            holder.itemView.alpha = 0f
            holder.itemView.translationX = -50f
            holder.itemView.animate()
                .alpha(1f)
                .translationX(0f)
                .setDuration(400)
                .setStartDelay(800L + (position * 100L))
                .start()

            // 2. Active Dot Pulse
            ObjectAnimator.ofFloat(holder.activeDot, "scaleX", 1f, 1.5f, 1f).apply {
                duration = 2000
                repeatCount = ValueAnimator.INFINITE
                start()
            }
            ObjectAnimator.ofFloat(holder.activeDot, "scaleY", 1f, 1.5f, 1f).apply {
                duration = 2000
                repeatCount = ValueAnimator.INFINITE
                start()
            }

            // 3. Metallic Sweep (Shimmer)
            holder.itemView.setOnFocusChangeListener { _, hasFocus ->
                if (hasFocus) {
                    holder.shimmer.alpha = 0.3f
                    ObjectAnimator.ofFloat(holder.shimmer, "translationX", -200f, holder.itemView.width.toFloat()).apply {
                        duration = 1000
                        start()
                    }
                }
            }
            holder.itemView.setOnClickListener {
                // Trigger shimmer on click for mobile feel
                holder.shimmer.alpha = 0.2f
                ObjectAnimator.ofFloat(holder.shimmer, "translationX", -200f, holder.itemView.width.toFloat()).apply {
                    duration = 800
                    start()
                }
            }

            // 4. Avatar Rotation
            holder.imgAvatar.setOnClickListener {
                it.animate().rotationBy(360f).setDuration(500).start()
            }
        }

        override fun getItemCount() = items.size
    }
}
