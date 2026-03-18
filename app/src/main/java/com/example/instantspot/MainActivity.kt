package com.example.instantspot

import android.Manifest
import android.util.Log
import android.annotation.SuppressLint
import android.content.Intent
import android.content.IntentSender
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import com.example.instantspot.fragments.LeaderboardFragment
import com.example.instantspot.fragments.ProfileFragment
import com.example.instantspot.fragments.SpotGuideFragment
import com.example.instantspot.fragments.SpotReviewsFragment
import com.google.firebase.auth.FirebaseAuth
import com.example.instantspot.view.KineticBottomNav
import com.google.firebase.firestore.FirebaseFirestore
import com.example.instantspot.model.PlaceMarker
import com.example.instantspot.model.TravelMode
import com.example.instantspot.view.PulsingDotView
import com.example.instantspot.network.RetrofitClient
import com.example.instantspot.viewmodel.PlacesViewModel
import com.google.android.gms.common.api.ResolvableApiException
import com.google.android.gms.location.*
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.OnMapReadyCallback
import com.google.android.gms.maps.SupportMapFragment
import com.google.android.gms.maps.model.*
import com.google.android.gms.tasks.Task
import com.google.maps.android.PolyUtil
import com.example.instantspot.data.HistoryManager
import android.os.Vibrator
import android.os.VibrationEffect
import android.os.Build
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.animation.OvershootInterpolator
import java.util.Calendar

class MainActivity : AppCompatActivity(), OnMapReadyCallback {

    // ── Views ────────────────────────────────────────────────────────────────
    private lateinit var tabSpotGuide: LinearLayout
    private lateinit var tabSpotReviews: LinearLayout
    private lateinit var tabSpotGuideText: TextView
    private lateinit var tabSpotReviewsText: TextView
    private lateinit var tabSpotGuideIcon: ImageView
    private lateinit var tabSpotReviewsIcon: ImageView
    private lateinit var fragmentContainer: View
    private lateinit var kineticBackground: com.example.instantspot.view.KineticParticleView
    private lateinit var panelDivider: View
    private lateinit var scanText: TextView
    private lateinit var signInButton: LinearLayout
    private lateinit var signInText: TextView
    private lateinit var tvCheckInSpotName: TextView
    private lateinit var ivProfileHeader: ImageView
    private lateinit var cardProfileHeader: View
    
    // Spot Info Panel (Global members for safety)
    private lateinit var spotInfoPanel: View
    private lateinit var spotTitle: TextView
    private lateinit var spotSubtitle: TextView
    private lateinit var spotDistance: TextView
    private lateinit var spotImage: ImageView
    private lateinit var closeButton: ImageView
    private lateinit var btnDirections: View
    private lateinit var tvWeatherToday: TextView
    private lateinit var tvWeatherTomorrow: TextView
    private var activeMarker: Marker? = null
    private var hasPerformedInitialZoom = false
    
    // InfoPanel Views
    private lateinit var infoPanel: View
    private lateinit var tvInfoPlaceName: TextView
    private lateinit var tvInfoDistValue: TextView
    private lateinit var tvInfoTimeValue: TextView
    private lateinit var btnModeCar: View
    private lateinit var btnModeBike: View
    private var offPathCount = 0 // CTO FIX: 3-count confirmation tracker
    private lateinit var btnModeWalk: View
    private lateinit var ivCarIcon: ImageView
    private lateinit var ivBikeIcon: ImageView
    private lateinit var ivWalkIcon: ImageView
    private lateinit var tvCarLabel: TextView
    private lateinit var tvBikeLabel: TextView
    private lateinit var tvWalkLabel: TextView
    private lateinit var btnCloseInfo: View

    // Navigation State
    private var lastRouteUserLocation: LatLng? = null
    private val REROUTE_THRESHOLD_METERS = 20.0
    private var lastRerouteTime = 0L
    private lateinit var fusedLocationClient: FusedLocationProviderClient
    private lateinit var locationCallback: LocationCallback

    // Phase 1 Optimization Members
    private var lastCheckLatLng: LatLng? = null
    private var lastCheckTime: Long = 0
    private val CHECK_DIST_THRESHOLD = 20.0 // 20 meters
    private val CHECK_TIME_THRESHOLD = 10000L // 10 seconds

    // ── Map & State ──────────────────────────────────────────────────────────
    private var googleMap: GoogleMap? = null
    private var currentRoutePolyline: Polyline? = null
    private var userLatLng: LatLng? = null
    private var lastScanLatLng: LatLng? = null
    private var activeTab: String? = null
    private lateinit var kineticNav: KineticBottomNav
    private var isInitialRouteFetch = false // Prevents animation during re-routing
    private lateinit var auth: FirebaseAuth

    // ── ViewModel & History ─────────────────────────────────────────────────
    private lateinit var placesViewModel: PlacesViewModel
    private lateinit var historyManager: HistoryManager
    private lateinit var checkInOverlay: View

    // ── Location permission launcher ─────────────────────────────────────────
    private val locationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { permissions ->
            val fineGranted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] ?: false
            val coarseGranted = permissions[Manifest.permission.ACCESS_COARSE_LOCATION] ?: false

            if (fineGranted || coarseGranted) {
                checkGPSEnabled()
            } else {
                Toast.makeText(this, "Location permission denied. Cannot find spots.", Toast.LENGTH_LONG).show()
                scanText.text = "LOCATION DENIED"
            }
        }

    // ── GPS Enable launcher ──────────────────────────────────────────────────
    private val resolutionForResult =
        registerForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
            if (result.resultCode == RESULT_OK) {
                fetchLocationAndPlaces()
            } else {
                Toast.makeText(this, "Device GPS must be enabled to explore.", Toast.LENGTH_LONG).show()
                scanText.text = "GPS REQUIRED"
            }
        }

    // ── Lifecycle ────────────────────────────────────────────────────────────

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        auth = FirebaseAuth.getInstance()
        bindViews()
        setupTabs()
        setupBottomNav()

        // Init Map
        val mapFragment = supportFragmentManager.findFragmentById(R.id.mapView) as SupportMapFragment
        mapFragment.getMapAsync(this)

        placesViewModel = ViewModelProvider(this)[PlacesViewModel::class.java]
        observeViewModel()

        checkLocationPermission()

        // Initialize History & Location Services
        historyManager = HistoryManager.getInstance(this)
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)
        setupLocationCallback()

        setupAuthUI()
        
        // CTO FIX: Hidden API Observability Dashboard
        scanText.setOnLongClickListener {
            val summary = com.example.instantspot.util.ApiLogger.getSummary()
            AlertDialog.Builder(this)
                .setTitle("CTO API Observability")
                .setMessage(summary)
                .setPositiveButton("OK", null)
                .setNeutralButton("Reset") { _, _ -> 
                    com.example.instantspot.util.ApiLogger.totalEstimatedCost = 0.0
                    // In a real app, you'd clear the history list too
                }
                .show()
            true
        }
    }

    private fun setupAuthUI() {
        signInButton.setOnClickListener {
            if (auth.currentUser != null) {
                // Handle logout or profile
                auth.signOut()
            } else {
                startActivity(Intent(this, AuthActivity::class.java))
            }
        }

        auth.addAuthStateListener { firebaseAuth ->
            val user = firebaseAuth.currentUser
            if (user != null) {
                // Fetch name from firestore
                FirebaseFirestore.getInstance().collection("users").document(user.uid).get()
                    .addOnSuccessListener { doc ->
                        val name = doc.getString("name") ?: "USER"
                        signInText.text = name.uppercase()
                        
                        val photoUrl = doc.getString("photoUrl")
                        if (!photoUrl.isNullOrEmpty()) {
                            cardProfileHeader.visibility = View.VISIBLE
                            com.bumptech.glide.Glide.with(this)
                                .load(photoUrl)
                                .circleCrop()
                                .into(ivProfileHeader)
                        } else {
                            cardProfileHeader.visibility = View.GONE
                        }
                    }
                    .addOnFailureListener {
                        signInText.text = "USER"
                        cardProfileHeader.visibility = View.GONE
                    }
            } else {
                signInText.text = "GUEST"
                cardProfileHeader.visibility = View.GONE
            }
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

        // Entrance Animation
        navInclude.translationY = 300f
        navInclude.alpha = 0f
        navInclude.animate()
            .translationY(0f)
            .alpha(1f)
            .setDuration(800)
            .setInterpolator(android.view.animation.OvershootInterpolator(1.2f))
            .start()

        // Initial State
        kineticNav.selectTab("home", animate = false)
        activeTab = "home"

        items["home"]?.root?.setOnClickListener { switchNav("home") }
        items["leaderboard"]?.root?.setOnClickListener { switchNav("leaderboard") }
        items["profile"]?.root?.setOnClickListener { switchNav("profile") }
    }


    private fun switchNav(target: String) {
        if (activeTab == target && target != "home") return
        
        when (target) {
            "home" -> {
                kineticNav.selectTab("home")
                fragmentContainer.visibility = View.GONE
                panelDivider.visibility = View.GONE
                activeTab = "home"
            }
            "leaderboard" -> {
                val intent = Intent(this, LeaderboardActivity::class.java)
                intent.flags = Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
                startActivity(intent)
                overridePendingTransition(0, 0)
            }
            "profile" -> {
                val intent = Intent(this, ProfileActivity::class.java)
                intent.flags = Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
                startActivity(intent)
                overridePendingTransition(0, 0)
            }
        }
    }

    private fun showFragment(fragment: Fragment) {
        fragmentContainer.visibility = View.VISIBLE
        panelDivider.visibility = View.VISIBLE
        supportFragmentManager.beginTransaction()
            .setCustomAnimations(R.anim.slide_down_enter, R.anim.slide_up_exit)
            .replace(R.id.fragmentContainer, fragment)
            .commit()
    }

    // ── Maps API Setup ───────────────────────────────────────────────────────

    @SuppressLint("MissingPermission")
    override fun onMapReady(map: GoogleMap) {
        googleMap = map
        
        // Initial snap to last location if available
        fusedLocationClient.lastLocation.addOnSuccessListener { location ->
            if (location != null && !hasPerformedInitialZoom) {
                val latLng = LatLng(location.latitude, location.longitude)
                googleMap?.moveCamera(CameraUpdateFactory.newLatLngZoom(latLng, 15f))
                hasPerformedInitialZoom = true
                placesViewModel.updateUserLocation(latLng)
            }
        }
        
        // Apply custom dark matter styling
        try {
            val success = map.setMapStyle(MapStyleOptions.loadRawResourceStyle(this, R.raw.map_style_dark))
            if (!success) Toast.makeText(this, "Style parsing failed.", Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            e.printStackTrace()
        }

        map.uiSettings.isMapToolbarEnabled = false
        map.uiSettings.isCompassEnabled = false

        // Initialize Spot Info Panel members (bound earlier in bindViews)
        
        googleMap?.setOnMarkerClickListener { marker ->
            val place = marker.tag as? PlaceMarker ?: return@setOnMarkerClickListener true
            activeMarker = marker
            
            // Populate Native Spot Info Panel
            spotTitle.text = place.name
            spotSubtitle.text = place.category.replace("_", " ").replaceFirstChar { it.uppercase() }
            
            val distanceLabel = place.distanceLabel
            spotDistance.text = if (distanceLabel.isNotEmpty()) "$distanceLabel away" else "-- km away"

            // Fetch Weather for this spot
            placesViewModel.fetchWeather(place.latitude, place.longitude)

            // Load Image via Proxy
            if (place.photoName != null) {
                val photoUrl = "${RetrofitClient.PROXY_BASE_URL}api/google/photo?name=${place.photoName}"
                com.bumptech.glide.Glide.with(this)
                    .load(photoUrl)
                    .transform(com.bumptech.glide.load.resource.bitmap.CenterCrop(), com.bumptech.glide.load.resource.bitmap.RoundedCorners(24))
                    .into(spotImage)
            } else {
                spotImage.setImageDrawable(null)
            }

            // Fast-Zoom Camera Animation (Leaflet flyTo equivalent)
            val targetLatLng = LatLng(marker.position.latitude + 0.002, marker.position.longitude)
            
            googleMap?.animateCamera(CameraUpdateFactory.newLatLngZoom(targetLatLng, 15f), 400, object : GoogleMap.CancelableCallback {
                override fun onFinish() { updatePanelPosition() }
                override fun onCancel() { updatePanelPosition() }

                private fun updatePanelPosition() {
                    if (isDestroyed || isFinishing) return
                    spotInfoPanel.visibility = View.VISIBLE
                    spotInfoPanel.post { 
                        val map = googleMap ?: return@post
                        val markerRef = activeMarker ?: return@post
                        val screenPosition = map.projection.toScreenLocation(markerRef.position)
                        val density = resources.displayMetrics.density
                        val widthPx = 280 * density
                        val yOffset = 40 * density
                        
                        spotInfoPanel.x = screenPosition.x.toFloat() - (widthPx / 2f)
                        spotInfoPanel.y = screenPosition.y.toFloat() - spotInfoPanel.height.toFloat() - yOffset
                    }
                }
            })

            true 
        }
        
        googleMap?.setOnCameraMoveListener {
            if (isDestroyed || isFinishing) return@setOnCameraMoveListener
            val map = googleMap ?: return@setOnCameraMoveListener
            val marker = activeMarker ?: return@setOnCameraMoveListener
            
            if (spotInfoPanel.visibility == View.VISIBLE) {
                try {
                    val screenPosition = map.projection.toScreenLocation(marker.position)
                    val density = resources.displayMetrics.density
                    val widthPx = 280 * density
                    val yOffset = 40 * density
                    
                    spotInfoPanel.x = screenPosition.x.toFloat() - (widthPx / 2f)
                    spotInfoPanel.y = screenPosition.y.toFloat() - spotInfoPanel.height.toFloat() - yOffset
                } catch (e: Exception) {
                    spotInfoPanel.visibility = View.GONE
                }
            }
        }
        
        googleMap?.setOnMapClickListener {
            if (spotInfoPanel.visibility == View.VISIBLE) {
                hideSpotPanel()
            }
        }

        // If we already resolved GPS before the map loaded, update camera now
        userLatLng?.let { loc ->
            googleMap?.moveCamera(CameraUpdateFactory.newLatLngZoom(loc, 13f))
        }

        // Observe Weather
        placesViewModel.currentWeather.observe(this) { weather ->
            if (isDestroyed || isFinishing) return@observe
            if (weather != null) {
                val today = Calendar.getInstance()
                val tomorrow = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, 1) }

                var todayMax = -999.0
                var tomorrowMax = -999.0

                weather.list?.forEach { item ->
                    val cal = Calendar.getInstance().apply { timeInMillis = item.dt * 1000 }
                    if (cal.get(Calendar.YEAR) == today.get(Calendar.YEAR) && cal.get(Calendar.DAY_OF_YEAR) == today.get(Calendar.DAY_OF_YEAR)) {
                        if (item.main.tempMax > todayMax) todayMax = item.main.tempMax
                    } else if (cal.get(Calendar.YEAR) == tomorrow.get(Calendar.YEAR) && cal.get(Calendar.DAY_OF_YEAR) == tomorrow.get(Calendar.DAY_OF_YEAR)) {
                        if (item.main.tempMax > tomorrowMax) tomorrowMax = item.main.tempMax
                    }
                }

                tvWeatherToday.text = if (todayMax != -999.0) "${todayMax.toInt()}° TODAY" else "--° TODAY"
                tvWeatherTomorrow.text = if (tomorrowMax != -999.0) "${tomorrowMax.toInt()}° TMRW" else "--° TMRW"
            } else {
                tvWeatherToday.text = "--° TODAY"
                tvWeatherTomorrow.text = "--° TMRW"
            }
        }
    }

    private fun bindViews() {
        tabSpotGuide       = findViewById(R.id.tabSpotGuide)
        tabSpotReviews     = findViewById(R.id.tabSpotReviews)
        tabSpotGuideText   = findViewById(R.id.tabSpotGuideText)
        tabSpotReviewsText = findViewById(R.id.tabSpotReviewsText)
        tabSpotGuideIcon   = findViewById(R.id.tabSpotGuideIcon)
        tabSpotReviewsIcon = findViewById(R.id.tabSpotReviewsIcon)
        fragmentContainer  = findViewById(R.id.fragmentContainer)
        kineticBackground  = findViewById(R.id.kineticBackground)
        panelDivider       = findViewById(R.id.panelDivider)
        scanText           = findViewById(R.id.scanText)
        signInButton       = findViewById(R.id.signInButton)
        signInText         = findViewById(R.id.signInText)
        ivProfileHeader    = findViewById(R.id.ivProfileHeader)
        cardProfileHeader  = findViewById(R.id.cardProfileHeader)
        
        // Setup Spot Info Panel
        spotInfoPanel      = findViewById<View>(R.id.spotInfoPanel)
        spotTitle          = spotInfoPanel.findViewById<TextView>(R.id.spotTitle)
        spotSubtitle       = spotInfoPanel.findViewById<TextView>(R.id.spotSubtitle)
        spotDistance       = spotInfoPanel.findViewById<TextView>(R.id.tvDistance)
        spotImage          = spotInfoPanel.findViewById<ImageView>(R.id.spotImage)
        closeButton        = spotInfoPanel.findViewById<ImageView>(R.id.closeButton)
        btnDirections      = spotInfoPanel.findViewById<View>(R.id.btnDirections)
        tvWeatherToday     = spotInfoPanel.findViewById<TextView>(R.id.tvWeatherToday)
        tvWeatherTomorrow  = spotInfoPanel.findViewById<TextView>(R.id.tvWeatherTomorrow)

        checkInOverlay     = findViewById<View>(R.id.checkInOverlay)
        tvCheckInSpotName  = findViewById<TextView>(R.id.tvCheckInSpotName)

        val navInclude = findViewById<View>(R.id.navBarInclude)

        // Setup InfoPanel Views
        infoPanel = findViewById(R.id.infoPanelInclude)
        tvInfoPlaceName = infoPanel.findViewById(R.id.tvPlaceName)
        tvInfoDistValue = infoPanel.findViewById(R.id.tvLiveDistValue)
        tvInfoTimeValue = infoPanel.findViewById(R.id.tvLiveTimeValue)
        btnModeCar = infoPanel.findViewById(R.id.btnModeCar)
        btnModeBike = infoPanel.findViewById(R.id.btnModeBike)
        btnModeWalk = infoPanel.findViewById(R.id.btnModeWalk)
        ivCarIcon = infoPanel.findViewById(R.id.ivCar)
        ivBikeIcon = infoPanel.findViewById(R.id.ivBike)
        ivWalkIcon = infoPanel.findViewById(R.id.ivWalk)
        tvCarLabel = infoPanel.findViewById(R.id.tvCarLabel)
        tvBikeLabel = infoPanel.findViewById(R.id.tvBikeLabel)
        tvWalkLabel = infoPanel.findViewById(R.id.tvWalkLabel)
        btnCloseInfo = infoPanel.findViewById(R.id.btnClosePanel)

        btnModeCar.setOnClickListener { placesViewModel.setTravelMode(TravelMode.CAR) }
        btnModeBike.setOnClickListener { placesViewModel.setTravelMode(TravelMode.BIKE) }
        btnModeWalk.setOnClickListener { placesViewModel.setTravelMode(TravelMode.WALK) }
        btnCloseInfo.setOnClickListener { 
            placesViewModel.setInfoPanelVisible(false)
            placesViewModel.clearRoute()
        }

        closeButton.setOnClickListener { hideSpotPanel() }
        btnDirections.setOnClickListener { 
            val marker = activeMarker ?: return@setOnClickListener
            hideSpotPanel()
            val dest = marker.position
            placesViewModel.setNavigationDestination(dest)
            tvInfoPlaceName.text = marker.title
            userLatLng?.let { origin ->
                isInitialRouteFetch = true
                val mode = placesViewModel.travelMode.value ?: TravelMode.WALK
                placesViewModel.fetchRoute(origin.latitude, origin.longitude, dest.latitude, dest.longitude, snapToRoad = true, mode = mode)
                placesViewModel.setInfoPanelVisible(true)
            }
        }
    }

    private fun hideSpotPanel() {
        spotInfoPanel.visibility = View.GONE
        activeMarker = null
        placesViewModel.clearWeather()
        placesViewModel.clearRoute()
        
        userLatLng?.let { loc ->
            googleMap?.animateCamera(CameraUpdateFactory.newLatLngZoom(loc, 13f), 400, null)
        }
    }

    // ── ViewModel observation ────────────────────────────────────────────────

    private fun observeViewModel() {
        placesViewModel.nearbyPlaces.observe(this) { places ->
            googleMap?.let { map ->
                map.clear() // clear old markers and routes
                currentRoutePolyline = null
                
                val customIcon = getCustomMarkerBitmap()

                places.forEach { place ->
                    val mOpt = MarkerOptions()
                        .position(LatLng(place.latitude, place.longitude))
                        .title(place.name)
                        .snippet(place.category)
                        .icon(customIcon)
                        
                    val marker = map.addMarker(mOpt)
                    marker?.tag = place // Attach the PlaceMarker object to the Google Marker for the InfoWindowAdapter
                }
            }
            if (places.isNotEmpty()) {
                scanText.text = "VIEWING ${places.size} SPOTS WITHIN 30 KM"
            }
        }

        placesViewModel.routePolyline.observe(this) { encodedPolyline ->
            googleMap?.let { map ->
                // Remove old route if exists
                currentRoutePolyline?.remove()

                if (!encodedPolyline.isNullOrEmpty()) {
                    val decodedPath = PolyUtil.decode(encodedPolyline).toMutableList()
                    
                    // "Full Reach" logic: If the destination is known, append it to the path 
                    // to bridge the gap between the snapped road and the marker.
                    placesViewModel.navigationDestination.value?.let { dest ->
                        val lastPoint = decodedPath.lastOrNull()
                        if (lastPoint != null) {
                            val gap = calculateDistance(lastPoint.latitude, lastPoint.longitude, dest.latitude, dest.longitude)
                            if (gap > 2.0) { // If gap > 2 meters, lead the user fully to the marker
                                decodedPath.add(dest)
                            }
                        }
                    }

                    val polylineOptions = PolylineOptions()
                        .addAll(decodedPath)
                        .color(android.graphics.Color.parseColor("#3B82F6")) // Vivid blue
                        .width(12f)
                        .geodesic(true)
                    
                    currentRoutePolyline = map.addPolyline(polylineOptions)

                    // Only animate camera on the initial "Get Directions" click, 
                    // not during background re-routing updates.
                    if (isInitialRouteFetch) {
                        isInitialRouteFetch = false
                        animateCameraAlongPath(decodedPath)
                    }
                }
            }
        }

        placesViewModel.isLoading.observe(this) { loading ->
            scanText.text = if (loading) "SCANNING SECTOR..." else scanText.text
        }

        placesViewModel.errorMessage.observe(this) { msg ->
            if (msg.isNotEmpty()) {
                Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
            }
        }

        placesViewModel.eta.observe(this) { eta ->
            tvInfoTimeValue.text = eta
        }

        placesViewModel.navigationDistance.observe(this) { dist ->
            tvInfoDistValue.text = dist
        }

        placesViewModel.isInfoPanelVisible.observe(this) { visible ->
            if (visible) {
                if (infoPanel.visibility != View.VISIBLE) {
                    infoPanel.visibility = View.VISIBLE
                    infoPanel.alpha = 0f
                    infoPanel.translationX = -300f
                    infoPanel.animate()
                        .alpha(1f)
                        .translationX(0f)
                        .setDuration(400)
                        .setInterpolator(android.view.animation.OvershootInterpolator(1.2f))
                        .start()
                }
            } else {
                if (infoPanel.visibility == View.VISIBLE) {
                    infoPanel.animate()
                        .alpha(0f)
                        .translationX(-300f)
                        .setDuration(300)
                        .withEndAction { infoPanel.visibility = View.GONE }
                        .start()
                }
            }
        }

        placesViewModel.travelMode.observe(this) { mode ->
            updateTravelModeUI(mode)
        }

        placesViewModel.userLocation.observe(this) { userLoc ->
            val marker = activeMarker ?: return@observe
            val place = marker.tag as? PlaceMarker ?: return@observe
            
            val liveDistance = calculateDistance(
                userLoc.latitude, userLoc.longitude,
                place.latitude, place.longitude
            )
            
            // Update original spot panel distance text (marker bubble)
            val label = if (liveDistance >= 1000)
                "${"%.1f".format(liveDistance / 1000)} km away"
            else
                "${liveDistance.toInt()} m away"
            spotDistance.text = label
        }
    }

    private fun updateTravelModeUI(mode: TravelMode) {
        val modes = listOf(
            TravelMode.CAR to (btnModeCar to (ivCarIcon to tvCarLabel)),
            TravelMode.BIKE to (btnModeBike to (ivBikeIcon to tvBikeLabel)),
            TravelMode.WALK to (btnModeWalk to (ivWalkIcon to tvWalkLabel))
        )

        modes.forEach { (m, views) ->
            val (btn, iconLabel) = views
            val (icon, label) = iconLabel
            if (m == mode) {
                btn.isSelected = true
                icon.setColorFilter(getColor(R.color.neon_green))
                label.setTextColor(getColor(R.color.neon_green))
            } else {
                btn.isSelected = false
                icon.setColorFilter(getColor(R.color.text_muted))
                label.setTextColor(getColor(R.color.text_muted))
            }
        }
        triggerHapticFeedback()
    }
    
    // Create the hollow white SVG marker from the provided path
    private fun getCustomMarkerBitmap(): BitmapDescriptor {
        val drawable = ContextCompat.getDrawable(this, R.drawable.ic_custom_marker)!!
        
        val bitmap = Bitmap.createBitmap(drawable.intrinsicWidth, drawable.intrinsicHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        
        return BitmapDescriptorFactory.fromBitmap(bitmap)
    }

    /**
     * Haversine formula to compute straight-line distance (metres).
     */
    private fun calculateDistance(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val R = 6371e3 // Earth radius in metres
        val phi1 = Math.toRadians(lat1)
        val phi2 = Math.toRadians(lat2)
        val deltaPhi = Math.toRadians(lat2 - lat1)
        val deltaLambda = Math.toRadians(lon2 - lon1)

        val a = kotlin.math.sin(deltaPhi / 2) * kotlin.math.sin(deltaPhi / 2) +
                kotlin.math.cos(phi1) * kotlin.math.cos(phi2) *
                kotlin.math.sin(deltaLambda / 2) * kotlin.math.sin(deltaLambda / 2)
        val c = 2 * kotlin.math.atan2(kotlin.math.sqrt(a), kotlin.math.sqrt(1 - a))

        return R * c
    }

    /**
     * Animates the camera from the last point (destination) to the first point (user) 
     * along the provided path over roughly 2 seconds.
     */
    /**
     * Cinematic Flyover: A multi-stage animation that zooms out,
     * flies along the path, and zooms back in.
     */
    private fun animateCameraAlongPath(path: List<LatLng>) {
        if (path.isEmpty()) return
        val map = googleMap ?: return

        val reversePath = path.asReversed()
        val animator = android.animation.ValueAnimator.ofFloat(0f, 1f)
        
        // Speed scaling: 80ms per point, minimum 2s, maximum 5s for cinematic feel
        animator.duration = (reversePath.size * 80L).coerceIn(2000L, 5000L)
        animator.interpolator = android.view.animation.AccelerateDecelerateInterpolator()
        
        animator.addUpdateListener { animation ->
            if (isDestroyed || isFinishing) {
                animator.cancel()
                return@addUpdateListener
            }
            val fraction = animation.animatedValue as Float
            val totalPoints = reversePath.size
            if (totalPoints < 2) return@addUpdateListener

            // Multi-Stage Cinematic Logic
            val zoom = when {
                fraction < 0.2f -> {
                    // Stage 1: Zoom Out (15f -> 13f)
                    val stageFrac = fraction / 0.2f
                    15f - (stageFrac * 2f)
                }
                fraction < 0.8f -> {
                    // Stage 2: Flyover (Stay around 13f - 14f)
                    val stageFrac = (fraction - 0.2f) / 0.6f
                    13f + (stageFrac * 1f)
                }
                else -> {
                    // Stage 3: Zoom In to User (14f -> 15.5f)
                    val stageFrac = (fraction - 0.8f) / 0.2f
                    14f + (stageFrac * 1.5f)
                }
            }

            val tilt = when {
                fraction < 0.2f -> fraction / 0.2f * 45f
                fraction < 0.8f -> 45f
                else -> 45f - ((fraction - 0.8f) / 0.2f * 15f)
            }

            val currentIdxF = fraction * (totalPoints - 1)
            val baseIdx = currentIdxF.toInt()
            val nextIdx = (baseIdx + 1).coerceAtMost(totalPoints - 1)
            val segmentFraction = currentIdxF - baseIdx

            val start = reversePath[baseIdx]
            val end = reversePath[nextIdx]

            val lat = start.latitude + (end.latitude - start.latitude) * segmentFraction
            val lng = start.longitude + (end.longitude - start.longitude) * segmentFraction
            
            val currentLatLng = LatLng(lat, lng)
            
            map.moveCamera(CameraUpdateFactory.newCameraPosition(
                CameraPosition.builder()
                    .target(currentLatLng)
                    .zoom(zoom)
                    .tilt(tilt)
                    .bearing(fraction * 360f / 4f) // Slight rotation during flyover
                    .build()
            ))
        }
        
        animator.start()
    }

    // ── Location ─────────────────────────────────────────────────────────────

    private fun checkLocationPermission() {
        val fineLocation = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarseLocation = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

        if (fineLocation || coarseLocation) {
            checkGPSEnabled()
        } else {
            if (shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_FINE_LOCATION)) {
                AlertDialog.Builder(this)
                    .setTitle("Location Needed")
                    .setMessage("InstantSpot requires location access to find and present the best tourist spots around you. Please grant this permission.")
                    .setPositiveButton("OK") { _, _ -> requestPermissionsSecurely() }
                    .setNegativeButton("Cancel") { dialog, _ -> 
                        dialog.dismiss() 
                        scanText.text = "LOCATION DENIED"
                    }
                    .create()
                    .show()
            } else {
                requestPermissionsSecurely()
            }
        }
    }

    private fun requestPermissionsSecurely() {
        locationPermissionLauncher.launch(
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
        )
    }

    private fun setupLocationCallback() {
        locationCallback = object : LocationCallback() {
            override fun onLocationResult(locationResult: LocationResult) {
                val location = locationResult.lastLocation ?: return
                
                // Accuracy Filter: Ignore "jumping" updates with high variance (> 30m)
                if (location.hasAccuracy() && location.accuracy > 30f) {
                    Log.d("MainActivity", "Jitter detected: Ignoring update with ${location.accuracy}m accuracy")
                    return
                }

                val newLatLng = LatLng(location.latitude, location.longitude)
                userLatLng = newLatLng
                
                // Update map UI to reflect new filtered location immediately
                // but don't force camera jump if we are in navigation mode
                if (!hasPerformedInitialZoom) {
                    googleMap?.animateCamera(CameraUpdateFactory.newLatLngZoom(newLatLng, 15f), 1000, null)
                    hasPerformedInitialZoom = true
                } else if (placesViewModel.navigationDestination.value == null) {
                    googleMap?.animateCamera(CameraUpdateFactory.newLatLng(newLatLng), 400, null)
                }

                // DISTANCE-GATED OPTIMIZATION (PHASE 1)
                val currentTime = System.currentTimeMillis()
                val distFromLast = lastCheckLatLng?.let { calculateDistance(it.latitude, it.longitude, newLatLng.latitude, newLatLng.longitude) } ?: 999.0
                val timeFromLast = currentTime - lastCheckTime

                if (distFromLast > CHECK_DIST_THRESHOLD || timeFromLast > CHECK_TIME_THRESHOLD) {
                    lastCheckLatLng = newLatLng
                    lastCheckTime = currentTime
                    
                    Log.d("MainActivity", "Throttled Logic Trigger: Dist ${"%.1f".format(distFromLast)}m, Time ${timeFromLast/1000}s")
                    
                    // 1. Check for Tourist Spot Check-in
                    runCheckInScans(newLatLng)
                    
                    // 2. Check for dynamic re-routing
                    handleNavigationUpdates(newLatLng)
                }
                
                // Update live location in ViewModel for distance calculations (Unthrottled for Smooth UI)
                placesViewModel.updateUserLocation(newLatLng)
            }
        }
    }

    private fun runCheckInScans(newLatLng: LatLng) {
        val allMarkers = placesViewModel.nearbyPlaces.value ?: emptyList()
        allMarkers.forEach { place ->
            val distance = calculateDistance(
                newLatLng.latitude, newLatLng.longitude,
                place.latitude, place.longitude
            )
            
            if (distance <= 25.0) {
                performCheckIn(place)
            }
        }
    }

    private fun handleNavigationUpdates(newLatLng: LatLng) {
        val destination = placesViewModel.navigationDestination.value
        val currentPath = currentRoutePolyline?.points

        if (destination != null && !currentPath.isNullOrEmpty()) {
            val currentTime = System.currentTimeMillis()
            val timeSinceLastReroute = currentTime - lastRerouteTime
            val REROUTE_COOLDOWN_MS = 60000L // Increased to 60 seconds (CTO Harden)

            val isOnPath = PolyUtil.isLocationOnPath(newLatLng, currentPath, true, 35.0)
            if (!isOnPath) {
                offPathCount++
                Log.d("MainActivity", "Off-path check: #$offPathCount / 3")
                
                currentRoutePolyline?.color = Color.parseColor("#FFA500") // Orange
                
                if (offPathCount >= 3 && timeSinceLastReroute > REROUTE_COOLDOWN_MS) {
                    Log.d("MainActivity", "User confirmed off-path: Triggering reroute")
                    offPathCount = 0
                    lastRerouteTime = currentTime
                    lastRouteUserLocation = newLatLng
                    val mode = placesViewModel.travelMode.value ?: TravelMode.WALK
                    
                    placesViewModel.fetchRoute(
                        newLatLng.latitude, newLatLng.longitude,
                        destination.latitude, destination.longitude,
                        snapToRoad = false, 
                        mode = mode
                    )
                }
            } else {
                if (offPathCount > 0) {
                    offPathCount = 0
                    currentRoutePolyline?.color = Color.parseColor("#3B82F6") // Back to Blue
                    Log.d("MainActivity", "User returned to path. Resetting.")
                }
            }
        }
    }


    private fun startLocationUpdates() {
        val locationRequest = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 5000)
            .setMinUpdateDistanceMeters(5f)
            .build()
            
        try {
            fusedLocationClient.requestLocationUpdates(locationRequest, locationCallback, mainLooper)
        } catch (e: SecurityException) {
            Log.e("MainActivity", "Location permission missing for updates")
        }
    }

    private fun stopLocationUpdates() {
        fusedLocationClient.removeLocationUpdates(locationCallback)
    }

    override fun onResume() {
        super.onResume()
        startLocationUpdates()
    }

    override fun onPause() {
        super.onPause()
        stopLocationUpdates()
    }

    private fun checkGPSEnabled() {
        val locationRequest = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 10000).build()
        val builder = LocationSettingsRequest.Builder().addLocationRequest(locationRequest)
        builder.setAlwaysShow(true)

        val settingsClient: SettingsClient = LocationServices.getSettingsClient(this)
        val task: Task<LocationSettingsResponse> = settingsClient.checkLocationSettings(builder.build())

        task.addOnSuccessListener { fetchLocationAndPlaces() }
        task.addOnFailureListener { exception ->
            if (exception is ResolvableApiException) {
                try {
                    val intentSenderRequest = IntentSenderRequest.Builder(exception.resolution.intentSender).build()
                    resolutionForResult.launch(intentSenderRequest)
                } catch (sendEx: IntentSender.SendIntentException) {
                    scanText.text = "GPS ERROR"
                }
            } else {
                scanText.text = "GPS UNAVAILABLE"
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun fetchLocationAndPlaces() {
        val fusedClient = LocationServices.getFusedLocationProviderClient(this)

        try {
            // Re-apply map blue dot since permission is now fully confirmed
            googleMap?.isMyLocationEnabled = true
            
            fusedClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)
                .addOnSuccessListener { location ->
                    if (location != null) {
                        val lat = location.latitude
                        val lon = location.longitude
                        userLatLng = LatLng(lat, lon)
                        
                        // Caching Optimization: Skip if stationary (moved < 10m)
                        val last = lastScanLatLng
                        if (last != null) {
                            val results = FloatArray(1)
                            android.location.Location.distanceBetween(last.latitude, last.longitude, lat, lon, results)
                            if (results[0] < 10.0) {
                                Log.d("MainActivity", "Stationary: Skipping fetch (moved ${results[0]}m)")
                                return@addOnSuccessListener
                            }
                        }
                        
                        lastScanLatLng = userLatLng
                        googleMap?.animateCamera(CameraUpdateFactory.newLatLngZoom(userLatLng!!, 13f))
                        placesViewModel.fetchNearbyPlaces(lat, lon)
                    } else {
                        fusedClient.lastLocation.addOnSuccessListener { last ->
                            if (last != null) {
                                userLatLng = LatLng(last.latitude, last.longitude)
                                googleMap?.animateCamera(CameraUpdateFactory.newLatLngZoom(userLatLng!!, 13f))
                                placesViewModel.fetchNearbyPlaces(last.latitude, last.longitude)
                            } else {
                                // Fallback to a hardcoded location if emulator provides null
                                val fallbackLat = 37.7749
                                val fallbackLon = -122.4194
                                userLatLng = LatLng(fallbackLat, fallbackLon)
                                googleMap?.animateCamera(CameraUpdateFactory.newLatLngZoom(userLatLng!!, 13f))
                                placesViewModel.fetchNearbyPlaces(fallbackLat, fallbackLon)
                                scanText.text = "USING FALLBACK LOCATION"
                                Toast.makeText(this@MainActivity, "Emulator location not set. Using SF fallback.", Toast.LENGTH_LONG).show()
                            }
                        }
                    }
                }
                .addOnFailureListener {
                    scanText.text = "LOCATION ERROR"
                    Toast.makeText(this, "Could not get location: ${it.message}", Toast.LENGTH_SHORT).show()
                }
        } catch (e: SecurityException) {
            scanText.text = "PERMISSION ERROR"
        }
    }

    // ── Tab switching ────────────────────────────────────────────────────────

    private fun setupTabs() {
        tabSpotGuide.setOnClickListener { if (activeTab == "guide") closePanel() else openTab("guide") }
        tabSpotReviews.setOnClickListener { if (activeTab == "reviews") closePanel() else openTab("reviews") }
    }

    private fun openTab(tab: String) {
        if (auth.currentUser == null) {
            val intent = android.content.Intent(this, AuthActivity::class.java)
            startActivity(intent) // Removed redundant FLOW signup since refined Auth handles it
            Toast.makeText(this, "Please sign up to access this feature", Toast.LENGTH_SHORT).show()
            return
        }

        val isSwitch = activeTab != null && activeTab != tab
        activeTab = tab

        kineticBackground.apply {
            visibility = View.VISIBLE
            alpha = 0f
            intensity = 0.3f
            animate().alpha(1f).setDuration(600).start()
        }

        fragmentContainer.apply {
            visibility = View.VISIBLE
            alpha = 0f
            scaleY = 0.8f
            pivotY = 0f // Expand from top
            animate()
                .alpha(1f)
                .scaleY(1f)
                .setDuration(500)
                .setInterpolator(OvershootInterpolator(0.6f))
                .withEndAction {
                    kineticBackground.intensity = 0.6f
                }
                .start()
        }

        panelDivider.apply {
            visibility = View.VISIBLE
            alpha = 0f
            animate().alpha(1f).setDuration(400).start()
        }

        val fragment = when (tab) {
            "guide"   -> SpotGuideFragment()
            else      -> SpotReviewsFragment()
        }

        val tx = supportFragmentManager.beginTransaction()
        if (isSwitch) {
            tx.setCustomAnimations(android.R.anim.fade_in, android.R.anim.fade_out)
        } else {
            tx.setCustomAnimations(R.anim.slide_down_enter, R.anim.stay)
        }
        tx.replace(R.id.fragmentContainer, fragment).commit()

        setAllTabsInactive()
        when (tab) {
            "guide" -> {
                tabSpotGuide.setBackgroundResource(R.drawable.bg_tab_active)
                tabSpotGuideIcon.animate().scaleX(1.2f).scaleY(1.2f).setDuration(200).start()
                tabSpotGuideIcon.setColorFilter(Color.WHITE)
                tabSpotGuideText.setTextColor(Color.WHITE)
            }
            "reviews" -> {
                tabSpotReviews.setBackgroundResource(R.drawable.bg_tab_active)
                tabSpotReviewsIcon.animate().scaleX(1.2f).scaleY(1.2f).setDuration(200).start()
                tabSpotReviewsIcon.setColorFilter(Color.WHITE)
                tabSpotReviewsText.setTextColor(Color.WHITE)
            }
        }
            
        triggerHapticFeedback()
    }

    internal fun closePanel() {
        val frag = supportFragmentManager.findFragmentById(R.id.fragmentContainer)
        val exitDuration = 300L

        kineticBackground.animate()
            .alpha(0f)
            .setDuration(300)
            .withEndAction { kineticBackground.visibility = View.GONE }
            .start()
        
        fragmentContainer.animate()
            .alpha(0f)
            .scaleY(0.8f)
            .setDuration(exitDuration)
            .withEndAction { 
                fragmentContainer.visibility = View.GONE
                kineticBackground.visibility = View.GONE
                panelDivider.visibility = View.GONE
                
                if (frag != null) {
                    supportFragmentManager.beginTransaction().remove(frag).commitAllowingStateLoss()
                }
            }
            .start()
            
        panelDivider.animate().alpha(0f).setDuration(exitDuration).start()
        
        activeTab = null
        setAllTabsInactive()
    }

    fun resetTabs() = closePanel()

    private fun setAllTabsInactive() {
        tabSpotGuide.setBackgroundResource(R.drawable.bg_tab_inactive)
        tabSpotReviews.setBackgroundResource(R.drawable.bg_tab_inactive)
        
        tabSpotGuideText.setTextColor(parseColor("#99FFFFFF"))
        tabSpotReviewsText.setTextColor(parseColor("#99FFFFFF"))
        
        tabSpotGuideIcon.animate().scaleX(1.0f).scaleY(1.0f).setDuration(200).start()
        tabSpotReviewsIcon.animate().scaleX(1.0f).scaleY(1.0f).setDuration(200).start()
        
        tabSpotGuideIcon.setColorFilter(Color.parseColor("#22C55E"))
        tabSpotReviewsIcon.setColorFilter(Color.parseColor("#22C55E"))
    }

    private fun parseColor(hex: String): Int = android.graphics.Color.parseColor(hex)

    /**
     * Records a visit to the spot and triggers the visual/haptic reward.
     */
    private fun performCheckIn(place: com.example.instantspot.model.PlaceMarker) {
        val isFirstVisit = historyManager.recordVisit(place.name) 
        if (isFirstVisit) {
            triggerHapticFeedback()
            showCheckInOverlay(place.name)
        }
    }

    private fun triggerHapticFeedback() {
        val vibrator = getSystemService(VIBRATOR_SERVICE) as Vibrator
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator.vibrate(VibrationEffect.createOneShot(300, VibrationEffect.DEFAULT_AMPLITUDE))
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(300)
        }
    }

    private fun showCheckInOverlay(spotName: String) {
        tvCheckInSpotName.text = spotName.uppercase()
        checkInOverlay.visibility = View.VISIBLE
        checkInOverlay.alpha = 0f
        
        // Premium Scanline Animation
        val scanLine = checkInOverlay.findViewById<View>(R.id.checkInScanLine)
        scanLine.translationY = -50f
        
        checkInOverlay.animate()
            .alpha(1f)
            .setDuration(400)
            .withEndAction {
                scanLine.animate()
                    .translationY(100f)
                    .setInterpolator(AccelerateDecelerateInterpolator())
                    .setDuration(1500)
                    .start()

                // Auto-hide after 3 seconds
                android.os.Handler(mainLooper).postDelayed({
                    checkInOverlay.animate()
                        .alpha(0f)
                        .setDuration(600)
                        .withEndAction { checkInOverlay.visibility = View.GONE }
                        .start()
                }, 3000)
            }
            .start()
    }
}