package com.example.nayakaghanasubrata.feature.map.presentation

import android.animation.ValueAnimator
import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.PointF
import android.location.Geocoder
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.TextWatcher
import android.util.Log
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewConfiguration
import android.view.inputmethod.EditorInfo
import android.view.animation.AnimationUtils
import android.view.animation.LinearInterpolator
import android.widget.ArrayAdapter
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.content.res.AppCompatResources
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.nayakaghanasubrata.R
import com.example.nayakaghanasubrata.core.preferences.AppPreferencesRepository
import com.example.nayakaghanasubrata.databinding.FragmentMapBinding
import com.example.nayakaghanasubrata.feature.map.custompin.CustomPinCatalog
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.material.chip.Chip
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.gms.tasks.CancellationTokenSource
import com.google.android.material.textfield.MaterialAutoCompleteTextView
import com.google.android.material.textfield.TextInputLayout
import com.google.android.material.textfield.TextInputEditText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.json.JSONArray
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.infowindow.InfoWindow
import java.util.Locale
import java.net.URL
import java.util.concurrent.TimeUnit
import java.time.LocalTime
import kotlin.coroutines.resume
import kotlin.math.abs
import kotlin.math.roundToInt

class MapFragment : Fragment() {

    private var _binding: FragmentMapBinding? = null
    private val binding get() = _binding!!

    private val viewModel: MapViewModel by viewModels()
    private lateinit var fusedLocationClient: FusedLocationProviderClient
    private var locationCallback: LocationCallback? = null
    private var hasCenteredOnUser = false
    private var searchJob: Job? = null
    private var searchSuggestJob: Job? = null

    private val memberMarkerMap = mutableMapOf<Int, MemberMarkerOverlay>()
    private val favoriteMarkerMap = mutableMapOf<Long, Marker>()
    private var selfMarkerOverlay: MemberMarkerOverlay? = null
    private var searchResultOverlay: Marker? = null
    private lateinit var preferencesRepository: AppPreferencesRepository
    private lateinit var searchSuggestionAdapter: ArrayAdapter<String>
    private var searchSuggestions: List<SearchSuggestion> = emptyList()
    private lateinit var searchPrefs: android.content.SharedPreferences
    private val recentQueries = mutableListOf<String>()
    private val placeSearchCache = linkedMapOf<String, List<PlaceCandidate>>()
    private val placeSearchClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .callTimeout(5, TimeUnit.SECONDS)
            .build()
    }
    private val longPressHandler = Handler(Looper.getMainLooper())
    private var pendingLongPress: Runnable? = null
    private var pendingLongPressProgress: Runnable? = null
    private var longPressAnimator: ValueAnimator? = null
    private var touchDownPoint: PointF? = null
    private val touchSlop by lazy { ViewConfiguration.get(requireContext()).scaledTouchSlop.toFloat() * 1.5f }

    companion object {
        private const val CURRENT_USER_MARKER_ID = -1
        private const val TAG = "MapFragment"
        private const val SEARCH_PREFS_NAME = "map_search_prefs"
        private const val SEARCH_RECENTS_KEY = "recent_queries"
        private const val SEARCH_RECENTS_MAX = 8
        private const val PLACE_SEARCH_CACHE_MAX = 40
        private const val NOMINATIM_SEARCH_URL = "https://nominatim.openstreetmap.org/search"
        private const val LONG_PRESS_DURATION_MS = 2000L
        private const val LONG_PRESS_PROGRESS_DELAY_MS = 450L
        private const val MAX_FAVORITE_NAME_LENGTH = 30
        private const val MAX_FAVORITE_DESCRIPTION_LENGTH = 50
        private const val MAX_FAVORITE_LOCATIONS = 7
        private const val RECENTER_MIN_ZOOM_LEVEL = 18.0
    }

    private sealed class SearchSuggestion {
        data class Member(val marker: MemberMarker) : SearchSuggestion()
        data class Favorite(val favorite: FavoriteLocation) : SearchSuggestion()
        data class Recent(val query: String) : SearchSuggestion()
        data class Place(
            val title: String,
            val subtitle: String,
            val point: GeoPoint
        ) : SearchSuggestion()
    }

    private data class PlaceCandidate(
        val title: String,
        val subtitle: String,
        val point: GeoPoint,
        val aliases: List<String> = emptyList(),
    )

    private data class LocalPlaceSeed(
        val title: String,
        val subtitle: String,
        val point: GeoPoint,
        val aliases: List<String>,
    )

    private val curatedPlaceSeeds = listOf(
        LocalPlaceSeed(
            title = "Institut Teknologi Bandung",
            subtitle = "Jl. Ganesha No.10, Bandung",
            point = GeoPoint(-6.89148, 107.61066),
            aliases = listOf("itb", "institut teknologi bandung", "kampus itb", "itb ganesha")
        ),
        LocalPlaceSeed(
            title = "Institut Teknologi Bandung Jatinangor",
            subtitle = "Jatinangor, Sumedang",
            point = GeoPoint(-6.92730, 107.77062),
            aliases = listOf("itb jatinangor", "kampus itb jatinangor")
        ),
        LocalPlaceSeed(
            title = "STEI ITB",
            subtitle = "Sekolah Teknik Elektro dan Informatika ITB",
            point = GeoPoint(-6.89070, 107.61048),
            aliases = listOf("stei", "stei itb", "informatika itb")
        ),
        LocalPlaceSeed(
            title = "Universitas Indonesia",
            subtitle = "Depok, Jawa Barat",
            point = GeoPoint(-6.36387, 106.82853),
            aliases = listOf("ui", "universitas indonesia")
        ),
        LocalPlaceSeed(
            title = "Institut Teknologi Sepuluh Nopember",
            subtitle = "Surabaya, Jawa Timur",
            point = GeoPoint(-7.28291, 112.79431),
            aliases = listOf("its", "institut teknologi sepuluh nopember")
        ),
    )

    private val favoriteCategoryOptions = listOf(
        "Rumah",
        "Sekolah",
        "Tempat kerja",
        "Kampus",
        "Tempat ibadah",
        "Tempat favorit",
    )

    private val locationPermLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val fine = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true
        val coarse = grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (fine || coarse) {
            viewModel.onPermissionGranted()
            startLocationUpdates()
        }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentMapBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        viewModel.initSession()
        preferencesRepository = AppPreferencesRepository(requireContext())
        searchPrefs = requireContext().getSharedPreferences(SEARCH_PREFS_NAME, Context.MODE_PRIVATE)
        recentQueries.clear()
        recentQueries.addAll(loadRecentQueries())

        setupOsmdroid()
        setupMap()
        setupMapTouchInteractions()
        setupSearchBar()
        setupClickListeners()
        checkLocationPermission()
        observeUiState()
    }

    override fun onResume() {
        super.onResume()
        binding.mapView.onResume()
        hasCenteredOnUser = false
        recenterToCurrentLocation(viewModel.uiState.value)
        if (hasLocationPermission()) {
            startLocationUpdates()
        }
        viewModel.registerOrientationSensor()
        viewModel.startSendingPresence()
    }

    override fun onPause() {
        super.onPause()
        binding.mapView.onPause()
        viewModel.unregisterOrientationSensor()
        viewModel.stopSendingPresence()
        if (::fusedLocationClient.isInitialized) {
            locationCallback?.let { callback ->
                fusedLocationClient.removeLocationUpdates(callback)
            }
        }
    }

    override fun onDestroyView() {
        searchJob?.cancel()
        searchSuggestJob?.cancel()
        cancelPendingLongPress()
        binding.mapView.overlays.clear()
        memberMarkerMap.clear()
        favoriteMarkerMap.clear()
        selfMarkerOverlay = null
        searchResultOverlay = null
        hasCenteredOnUser = false
        super.onDestroyView()
        _binding = null
    }

    private fun setupOsmdroid() {
        Configuration.getInstance().load(
            requireContext(),
            requireContext().getSharedPreferences("osmdroid", 0)
        )
        Configuration.getInstance().userAgentValue = requireContext().packageName
    }

    private fun setupMap() {
        binding.mapView.apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setBuiltInZoomControls(false)
            setMultiTouchControls(true)
            controller.setZoom(17.0)
            controller.setCenter(GeoPoint(-6.8915, 107.6107))
            minZoomLevel = 5.0
            maxZoomLevel = 20.0
        }
    }

    private fun setupSearchBar() {
        searchSuggestionAdapter = ArrayAdapter(
            requireContext(),
            android.R.layout.simple_dropdown_item_1line,
            mutableListOf()
        )

        binding.searchBar.apply {
            setAdapter(searchSuggestionAdapter)
            setOnFocusChangeListener { _, hasFocus ->
                if (hasFocus) {
                    requestSearchSuggestions(text?.toString().orEmpty())
                } else {
                    dismissDropDown()
                }
            }
            setOnItemClickListener { _, _, position, _ ->
                val picked = searchSuggestions.getOrNull(position) ?: return@setOnItemClickListener
                applySuggestion(picked)
            }
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit

                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                    requestSearchSuggestions(s?.toString().orEmpty())
                }

                override fun afterTextChanged(s: Editable?) = Unit
            })
        }
    }

    private fun setupClickListeners() {
        binding.btnCloseUserInfo.setOnClickListener {
            hideUserInfoCard()
            viewModel.onDismissMarkerInfo()
        }

        binding.btnSendGreeting.setOnClickListener {
            val marker = viewModel.uiState.value.selectedMarker ?: return@setOnClickListener
            val message = defaultGreetingFor(marker.fullName)
            viewModel.sendGreetingToSelectedMarker(message)
        }

        binding.btnBookmarkLocations.setOnClickListener {
            showFavoriteLocationsDialog()
        }

        binding.btnZoomIn.setOnClickListener {
            val nextZoom = (binding.mapView.zoomLevelDouble + 1.0)
                .coerceAtMost(binding.mapView.maxZoomLevel)
            binding.mapView.controller.setZoom(nextZoom)
        }

        binding.btnZoomOut.setOnClickListener {
            val nextZoom = (binding.mapView.zoomLevelDouble - 1.0)
                .coerceAtLeast(binding.mapView.minZoomLevel)
            binding.mapView.controller.setZoom(nextZoom)
        }

        binding.btnCenterSelf.setOnClickListener {
            val state = viewModel.uiState.value
            if (!state.hasLocationFix) {
                Toast.makeText(requireContext(), "Lokasi saat ini belum tersedia.", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            dismissMapTransientUi()
            recenterToCurrentLocation(state)
        }

        binding.searchBar.setOnEditorActionListener { _, actionId, event ->
            val searchTriggered = actionId == EditorInfo.IME_ACTION_SEARCH ||
                (event?.action == KeyEvent.ACTION_DOWN && event.keyCode == KeyEvent.KEYCODE_ENTER)
            if (!searchTriggered) return@setOnEditorActionListener false

            performMapSearch(binding.searchBar.text?.toString().orEmpty(), fromSuggestion = null)
            true
        }
    }

    private fun setupMapTouchInteractions() {
        binding.mapView.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    dismissMapTransientUi()
                    touchDownPoint = PointF(event.x, event.y)
                    pendingLongPressProgress = Runnable {
                        startLongPressProgress(event.x, event.y)
                    }.also {
                        longPressHandler.postDelayed(it, LONG_PRESS_PROGRESS_DELAY_MS)
                    }
                    val x = event.x
                    val y = event.y
                    pendingLongPress = Runnable {
                        stopLongPressProgress()
                        val mapView = _binding?.mapView ?: return@Runnable
                        if (viewModel.uiState.value.favoriteLocations.size >= MAX_FAVORITE_LOCATIONS) {
                            Toast.makeText(
                                requireContext(),
                                "Maksimum favorite location adalah $MAX_FAVORITE_LOCATIONS tempat. Hapus salah satu bookmark terlebih dahulu.",
                                Toast.LENGTH_SHORT
                            ).show()
                            return@Runnable
                        }
                        val geo = mapView.projection.fromPixels(x.roundToInt(), y.roundToInt())
                        mapView.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                        showAddFavoriteDialog(GeoPoint(geo.latitude, geo.longitude))
                    }.also { longPressHandler.postDelayed(it, LONG_PRESS_DURATION_MS) }
                }

                MotionEvent.ACTION_MOVE -> {
                    val down = touchDownPoint
                    if (down != null && (abs(event.x - down.x) > touchSlop || abs(event.y - down.y) > touchSlop)) {
                        cancelPendingLongPress()
                    }
                }

                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL, MotionEvent.ACTION_POINTER_DOWN -> {
                    cancelPendingLongPress()
                }
            }
            false
        }
    }

    private fun checkLocationPermission() {
        if (hasLocationPermission()) {
            viewModel.onPermissionGranted()
            startLocationUpdates()
        } else {
            locationPermLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    private fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.ACCESS_FINE_LOCATION)
        val coarse = ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.ACCESS_COARSE_LOCATION)
        return fine == PackageManager.PERMISSION_GRANTED || coarse == PackageManager.PERMISSION_GRANTED
    }

    private fun startLocationUpdates() {
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(requireActivity())
        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 500L)
            .setMinUpdateIntervalMillis(250L)
            .setMaxUpdateDelayMillis(1000L)
            .build()

        try {
            locationCallback?.let { callback ->
                fusedLocationClient.removeLocationUpdates(callback)
            }

            val callback = object : LocationCallback() {
                override fun onLocationResult(result: LocationResult) {
                    result.lastLocation?.let { loc ->
                        viewModel.onLocationUpdated(loc.latitude, loc.longitude)
                    }
                }
            }
            locationCallback = callback

            fusedLocationClient.lastLocation.addOnSuccessListener { loc ->
                if (loc != null) {
                    viewModel.onLocationUpdated(loc.latitude, loc.longitude)
                } else {
                    val cts = CancellationTokenSource()
                    fusedLocationClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, cts.token)
                        .addOnSuccessListener { currentLoc ->
                            if (currentLoc != null) {
                                viewModel.onLocationUpdated(currentLoc.latitude, currentLoc.longitude)
                            }
                        }
                }
            }

            fusedLocationClient.requestLocationUpdates(
                request,
                callback,
                Looper.getMainLooper()
            )
        } catch (e: SecurityException) {
            // Permission was revoked between check and call. not sure yet what to do here
        }
    }

    private fun observeUiState() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { state ->
                    updateFamilyChips(state)
                    updateMarkers(state)
                    state.errorMessage?.let { message ->
                        Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show()
                        viewModel.consumeErrorMessage()
                    }
                    state.selectedMarker?.let { showUserInfoCard(it) }
                        ?: run { if (binding.userInfoCard.visibility == View.VISIBLE) hideUserInfoCard() }
                }
            }
        }
    }

    private fun updateFamilyChips(state: MapUiState) {
        val group = binding.familyChipGroup
        val needsRebuild = group.childCount != state.familyChips.size ||
            (0 until group.childCount).any { index ->
                (group.getChildAt(index) as? Chip)?.tag != state.familyChips[index].id
            }

        if (needsRebuild) {
            group.removeAllViews()
            state.familyChips.forEach { chip ->
                val chipView = Chip(requireContext()).apply {
                    tag = chip.id
                    text = chip.name
                    isCheckable = true
                    chipCornerRadius = 50f
                    setOnCheckedChangeListener { _, checked ->
                        if (checked) viewModel.onFamilyChipSelected(chip.id)
                    }
                }
                group.addView(chipView)
            }
        }

        state.familyChips.forEachIndexed { index, chip ->
            val chipView = group.getChildAt(index) as? Chip ?: return@forEachIndexed
            val selected = chip.id == state.selectedFamilyId
            if (chipView.text != chip.name) {
                chipView.text = chip.name
            }
            if (chipView.isChecked != selected) {
                chipView.isChecked = selected
            }
            styleFamilyChip(chipView, selected)
        }
    }

    private fun updateMarkers(state: MapUiState) {
        val binding = _binding ?: return
        val mapView = binding.mapView

        if (!isAdded || view == null || !mapView.isAttachedToWindow) return

        val overlays = mapView.overlays

        val visibleMembers = state.memberMarkers.values
            .filter { shouldShowMarker(it, state) }
        val visibleIds = visibleMembers.map { it.userId }.toSet()

        val toRemove = memberMarkerMap.keys - visibleIds
        toRemove.forEach { uid ->
            memberMarkerMap[uid]?.let { overlays.remove(it) }
            memberMarkerMap.remove(uid)
        }

        visibleMembers.forEach { member ->
            upsertMarker(mapView, member)
        }

        updateFavoriteLocationMarkers(state, mapView)
        updateCurrentUserMarker(state, mapView)
        mapView.invalidate()
    }

    private fun shouldShowMarker(marker: MemberMarker, state: MapUiState): Boolean {
        if (state.selectedFamilyId == 0) return true
        return state.memberFamilyIds[marker.userId]?.contains(state.selectedFamilyId) == true
    }

    private fun updateFavoriteLocationMarkers(state: MapUiState, mapView: MapView) {
        val overlays = mapView.overlays
        val visibleIds = state.favoriteLocations.map { it.id }.toSet()
        val toRemove = favoriteMarkerMap.keys - visibleIds

        toRemove.forEach { id ->
            favoriteMarkerMap[id]?.let { overlays.remove(it) }
            favoriteMarkerMap.remove(id)
        }

        state.favoriteLocations.forEach { favorite ->
            favoriteMarkerMap[favorite.id]?.let { overlays.remove(it) }
            val marker = Marker(mapView).apply {
                position = GeoPoint(favorite.latitude, favorite.longitude)
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                title = favorite.name
                snippet = buildFavoriteSubtitle(favorite)
                icon = buildFavoriteMarkerIcon()
                infoWindow = buildFavoriteInfoWindow(mapView)
                setOnMarkerClickListener { clickedMarker, _ ->
                    dismissMapTransientUi()
                    clickedMarker.showInfoWindow()
                    true
                }
            }
            overlays.add(marker)
            favoriteMarkerMap[favorite.id] = marker
        }
    }

    private fun updateCurrentUserMarker(state: MapUiState, mapView: MapView) {
        if (!isAdded || view == null || !mapView.isAttachedToWindow) return
        if (!state.hasLocationFix) {
            selfMarkerOverlay?.let { mapView.overlays.remove(it) }
            selfMarkerOverlay = null
            return
        }

        val selfMarker = MemberMarker(
            userId = CURRENT_USER_MARKER_ID,
            fullName = viewModel.currentUserName,
            email = viewModel.currentUserEmail,
            latitude = state.currentLat,
            longitude = state.currentLng,
            rotation = state.currentRotation,
            batteryLevel = state.batteryLevel,
            isCharging = state.isCharging,
            internetStatus = state.internetStatus,
            profileImageUrl = viewModel.currentUserProfileImageUrl,
            profileImageVersion = viewModel.currentUserProfileImageVersion,
            isCurrentUser = true,
        )

        selfMarkerOverlay?.let { mapView.overlays.remove(it) }
        val overlay = runCatching {
            val selectedPinFile = preferencesRepository.getSelectedCustomPin()
                ?.let { CustomPinCatalog.resolveFile(requireContext(), it) }
            MemberMarkerOverlay(
                mapView = mapView,
                memberMarker = selfMarker,
                context = requireContext(),
                customPinFile = selectedPinFile,
                onClick = { viewModel.onMarkerTapped(it) }
            )
        }.getOrElse { throwable ->
            Log.w(TAG, "Skipping self marker render: map is not ready", throwable)
            return
        }
        mapView.overlays.add(overlay)
        selfMarkerOverlay = overlay

        if (state.hasLocationFix && !hasCenteredOnUser) {
            recenterToCurrentLocation(state)
        }
    }

    private fun showUserInfoCard(marker: MemberMarker) {
        val sharedFamilies = resolveFamilyNamesForMarker(marker)
        val greetingMessage = defaultGreetingFor(marker.fullName)
        with(binding) {
            tvUserName.text = marker.fullName
            tvUserEmail.text = marker.email
            tvUserAvatarInitial.text = marker.fullName.firstOrNull()?.uppercaseChar()?.toString() ?: "?"
            ivUserAvatarPhoto.loadProfileImage(marker.profileImageUrl.withCacheBust(marker.profileImageVersion))
            tvBatteryLevel.text = "${marker.batteryLevel}%"
            tvLocationCoords.text = "%.3f, %.3f".format(marker.latitude, marker.longitude)
            tvNetworkType.text = if (marker.internetStatus == "wifi") "Wi-Fi" else "Mobile"
            tvGreetingTitle.text = greetingMessage
            tvGreetingMeta.text = "${currentGreetingLabel()} · ${currentGreetingTimeLabel()}"
            tvGreetingSubtitle.text = "Auto-selected based on current time"
            btnSendGreeting.text = "Send $greetingMessage"
            ivNetworkIcon.setImageResource(
                if (marker.internetStatus == "wifi") R.drawable.ic_wifi else R.drawable.ic_mobile_data
            )
            renderFamilyBadges(sharedFamilies)

            if (userInfoCard.visibility != View.VISIBLE) {
                userInfoCard.visibility = View.VISIBLE
                userInfoCard.startAnimation(AnimationUtils.loadAnimation(requireContext(), R.anim.slide_up))
            }
        }
    }

    private fun renderFamilyBadges(families: List<String>) {
        val container = binding.memberFamilyBadgeContainer
        container.removeAllViews()
        binding.memberFamilyBadgeScroll.visibility = if (families.isEmpty()) View.GONE else View.VISIBLE
        families.forEachIndexed { index, familyName ->
            val badge = TextView(requireContext()).apply {
                text = familyName
                textSize = 12f
                setTextColor(Color.parseColor("#2D7DD2"))
                setPadding(dp(12), dp(6), dp(12), dp(6))
                background = AppCompatResources.getDrawable(requireContext(), R.drawable.bg_family_badge)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                ).apply {
                    marginEnd = if (index == families.lastIndex) 0 else dp(8)
                }
            }
            container.addView(badge)
        }
    }

    private fun resolveFamilyNamesForMarker(marker: MemberMarker): List<String> {
        val state = viewModel.uiState.value
        val familyIds = state.memberFamilyIds[marker.userId].orEmpty()
        return state.familyChips
            .filter { chip -> chip.id != 0 && familyIds.contains(chip.id) }
            .map { it.name }
    }

    private fun currentGreetingLabel(): String {
        return when {
            LocalTime.now().hour < 12 -> "MORNING"
            LocalTime.now().hour < 18 -> "AFTERNOON"
            else -> "NIGHT"
        }
    }

    private fun currentGreetingTimeLabel(): String {
        val now = LocalTime.now()
        val hour = ((now.hour + 11) % 12) + 1
        val minute = now.minute.toString().padStart(2, '0')
        val suffix = if (now.hour < 12) "AM" else "PM"
        return "$hour:$minute $suffix"
    }

    private fun defaultGreetingFor(fullName: String): String {
        val firstName = fullName.split(" ").firstOrNull().orEmpty().ifBlank { "there" }
        return when {
            LocalTime.now().hour < 12 -> "Good Morning, $firstName!"
            LocalTime.now().hour < 18 -> "Good Afternoon, $firstName!"
            else -> "Good Night, $firstName!"
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun hideUserInfoCard() {
        val binding = _binding ?: return
        if (binding.userInfoCard.visibility != View.VISIBLE) return

        val anim = AnimationUtils.loadAnimation(requireContext(), R.anim.slide_down)
        binding.userInfoCard.startAnimation(anim)
        binding.userInfoCard.visibility = View.GONE
    }

    private fun dismissMapTransientUi() {
        val binding = _binding ?: return
        stopLongPressProgress()
        InfoWindow.closeAllInfoWindowsOn(binding.mapView)
        hideUserInfoCard()
        viewModel.onDismissMarkerInfo()
    }

    private fun upsertMarker(mapView: MapView, marker: MemberMarker) {
        val overlays = mapView.overlays
        memberMarkerMap[marker.userId]?.let { overlays.remove(it) }

        val overlay = runCatching {
            MemberMarkerOverlay(
                mapView = mapView,
                memberMarker = marker,
                context = requireContext(),
                onClick = { viewModel.onMarkerTapped(it) }
            )
        }.getOrElse { throwable ->
            Log.w(TAG, "Skipping member marker render for userId=${marker.userId}", throwable)
            return
        }
        overlays.add(overlay)
        memberMarkerMap[marker.userId] = overlay
    }

    private fun recenterToCurrentLocation(state: MapUiState) {
        if (!state.hasLocationFix) return

        val point = GeoPoint(state.currentLat, state.currentLng)
        val targetZoom = maxOf(binding.mapView.zoomLevelDouble, RECENTER_MIN_ZOOM_LEVEL)
        binding.mapView.controller.setZoom(targetZoom)
        binding.mapView.controller.animateTo(point)
        hasCenteredOnUser = true
    }

    private fun requestSearchSuggestions(rawQuery: String) {
        val query = rawQuery.trim()
        searchSuggestJob?.cancel()

        if (query.isBlank()) {
            val state = viewModel.uiState.value
            updateSearchSuggestions(buildDefaultSuggestions(state))
            return
        }

        searchSuggestJob = viewLifecycleOwner.lifecycleScope.launch {
            delay(250L)
            val state = viewModel.uiState.value

            val favoriteSuggestions = state.favoriteLocations
                .asSequence()
                .mapNotNull { favorite ->
                    scoreFavoriteMatch(query, favorite)?.let { score ->
                        score to SearchSuggestion.Favorite(favorite)
                    }
                }
                .sortedBy { it.first }
                .map { it.second }
                .toList()

            val memberSuggestions = buildSearchableMembers(state, onlyVisible = true)
                .asSequence()
                .mapNotNull { member ->
                    scoreMemberMatch(query, member)?.let { score -> score to SearchSuggestion.Member(member) }
                }
                .sortedBy { it.first }
                .map { it.second }
                .toList()

            val placeSuggestions = if (query.length >= 2) {
                geocodeCandidates(query, maxResults = 5)
                    .map { candidate ->
                        SearchSuggestion.Place(
                            title = candidate.title,
                            subtitle = candidate.subtitle,
                            point = candidate.point,
                        )
                    }
            } else {
                emptyList()
            }

            val recentSuggestions = recentQueries
                .asSequence()
                .filter { it.contains(query, ignoreCase = true) }
                .sortedByDescending { it.startsWith(query, ignoreCase = true) }
                .map { SearchSuggestion.Recent(it) }
                .toList()

            updateSearchSuggestions(
                (favoriteSuggestions + memberSuggestions + placeSuggestions + recentSuggestions)
                    .distinctBy { suggestionLabel(it) }
                    .take(8)
            )
        }
    }

    private fun buildDefaultSuggestions(state: MapUiState): List<SearchSuggestion> {
        val recentSuggestions = recentQueries.map { SearchSuggestion.Recent(it) }
        val favoriteSuggestions = state.favoriteLocations
            .take(3)
            .map { SearchSuggestion.Favorite(it) }
        val memberSuggestions = buildSearchableMembers(state, onlyVisible = true)
            .take(4)
            .map { SearchSuggestion.Member(it) }

        return (favoriteSuggestions + recentSuggestions + memberSuggestions)
            .distinctBy { suggestionLabel(it) }
            .take(8)
    }

    private fun updateSearchSuggestions(suggestions: List<SearchSuggestion>) {
        searchSuggestions = suggestions
        val labels = suggestions.map { suggestionLabel(it) }
        searchSuggestionAdapter.clear()
        searchSuggestionAdapter.addAll(labels)
        searchSuggestionAdapter.notifyDataSetChanged()
        if (labels.isEmpty()) {
            binding.searchBar.dismissDropDown()
        } else if (binding.searchBar.hasFocus()) {
            binding.searchBar.showDropDown()
        }
    }

    private fun applySuggestion(suggestion: SearchSuggestion) {
        when (suggestion) {
            is SearchSuggestion.Favorite -> {
                binding.searchBar.setText(suggestion.favorite.name, false)
                performMapSearch(suggestion.favorite.name, fromSuggestion = suggestion)
            }

            is SearchSuggestion.Recent -> {
                binding.searchBar.setText(suggestion.query, false)
                performMapSearch(suggestion.query, fromSuggestion = null)
            }

            else -> {
                binding.searchBar.setText(suggestionLabel(suggestion), false)
                performMapSearch(binding.searchBar.text?.toString().orEmpty(), fromSuggestion = suggestion)
            }
        }
    }

    private fun suggestionLabel(suggestion: SearchSuggestion): String {
        return when (suggestion) {
            is SearchSuggestion.Member -> {
                val marker = suggestion.marker
                val selfTag = if (marker.isCurrentUser) " (You)" else ""
                "${marker.fullName}$selfTag - ${marker.email}"
            }

            is SearchSuggestion.Favorite -> {
                "${suggestion.favorite.name} - ${suggestion.favorite.criteria}"
            }

            is SearchSuggestion.Recent -> "Recent - ${suggestion.query}"
            is SearchSuggestion.Place -> "${suggestion.title} - ${suggestion.subtitle}"
        }
    }

    private fun performMapSearch(rawQuery: String, fromSuggestion: SearchSuggestion?) {
        val query = rawQuery.trim()
        if (query.isBlank()) return

        searchJob?.cancel()
        searchJob = viewLifecycleOwner.lifecycleScope.launch {
            if (fromSuggestion != null) {
                when (fromSuggestion) {
                    is SearchSuggestion.Favorite -> {
                        focusFavoriteLocation(fromSuggestion.favorite)
                        addRecentQuery(query)
                    }

                    is SearchSuggestion.Member -> {
                        focusMarker(fromSuggestion.marker)
                        addRecentQuery(query)
                    }

                    is SearchSuggestion.Place -> {
                        focusLocation(fromSuggestion.title, fromSuggestion.subtitle, fromSuggestion.point)
                        addRecentQuery(query)
                    }

                    is SearchSuggestion.Recent -> Unit
                }
                binding.searchBar.dismissDropDown()
                return@launch
            }

            val exactSuggestion = searchSuggestions.firstOrNull {
                suggestionLabel(it).equals(query, ignoreCase = true)
            }
            if (exactSuggestion != null) {
                applySuggestion(exactSuggestion)
                return@launch
            }

            val state = viewModel.uiState.value
            val favoriteMatch = findBestFavoriteMatch(query, state.favoriteLocations)
            if (favoriteMatch != null) {
                focusFavoriteLocation(favoriteMatch)
                addRecentQuery(query)
                binding.searchBar.dismissDropDown()
                return@launch
            }

            val visibleMembers = buildSearchableMembers(state, onlyVisible = true)
            val visibleMatch = findBestMemberMatch(query, visibleMembers)
            if (visibleMatch != null) {
                focusMarker(visibleMatch)
                addRecentQuery(query)
                binding.searchBar.dismissDropDown()
                return@launch
            }

            val hiddenMembers = buildSearchableMembers(state, onlyVisible = false)
                .filterNot { shouldShowMarker(it, state) || it.isCurrentUser }
            val hiddenMatch = findBestMemberMatch(query, hiddenMembers)
            if (hiddenMatch != null) {
                Toast.makeText(
                    requireContext(),
                    "Member ditemukan, tapi tidak ada di filter family yang aktif.",
                    Toast.LENGTH_SHORT
                ).show()
                binding.searchBar.dismissDropDown()
                return@launch
            }

            val location = geocodeCandidates(query, maxResults = 1).firstOrNull()
            if (location != null) {
                focusLocation(location.title, location.subtitle, location.point)
                addRecentQuery(query)
                binding.searchBar.dismissDropDown()
                return@launch
            }

            Toast.makeText(requireContext(), "Lokasi atau member tidak ditemukan.", Toast.LENGTH_SHORT).show()
            binding.searchBar.dismissDropDown()
        }
    }

    private fun buildSearchableMembers(state: MapUiState, onlyVisible: Boolean): List<MemberMarker> {
        val others = state.memberMarkers.values
            .filter { !onlyVisible || shouldShowMarker(it, state) }

        val self = if (state.hasLocationFix) {
            listOf(
                MemberMarker(
                    userId = CURRENT_USER_MARKER_ID,
                    fullName = viewModel.currentUserName,
                    email = viewModel.currentUserEmail,
                    latitude = state.currentLat,
                    longitude = state.currentLng,
                    rotation = state.currentRotation,
                    batteryLevel = state.batteryLevel,
                    isCharging = state.isCharging,
                    internetStatus = state.internetStatus,
                    profileImageUrl = viewModel.currentUserProfileImageUrl,
                    profileImageVersion = viewModel.currentUserProfileImageVersion,
                    isCurrentUser = true,
                )
            )
        } else {
            emptyList()
        }
        return self + others
    }

    private fun findBestMemberMatch(query: String, members: List<MemberMarker>): MemberMarker? {
        if (members.isEmpty()) return null

        return members
            .asSequence()
            .mapNotNull { member -> scoreMemberMatch(query, member)?.let { s -> s to member } }
            .sortedBy { it.first }
            .map { it.second }
            .firstOrNull()
    }

    private fun scoreMemberMatch(query: String, member: MemberMarker): Int? {
        val normalized = query.trim().lowercase(Locale.ROOT)
        if (normalized.isBlank()) return null
        val name = member.fullName.lowercase(Locale.ROOT)
        val email = member.email.lowercase(Locale.ROOT)
        return when {
            name == normalized || email == normalized -> 0
            name.startsWith(normalized) || email.startsWith(normalized) -> 1
            name.contains(normalized) || email.contains(normalized) -> 2
            else -> null
        }
    }

    private fun findBestFavoriteMatch(query: String, favorites: List<FavoriteLocation>): FavoriteLocation? {
        return favorites
            .asSequence()
            .mapNotNull { favorite -> scoreFavoriteMatch(query, favorite)?.let { score -> score to favorite } }
            .sortedBy { it.first }
            .map { it.second }
            .firstOrNull()
    }

    private fun scoreFavoriteMatch(query: String, favorite: FavoriteLocation): Int? {
        val normalized = query.trim().lowercase(Locale.ROOT)
        if (normalized.isBlank()) return null
        val name = favorite.name.lowercase(Locale.ROOT)
        val criteria = favorite.criteria.lowercase(Locale.ROOT)
        val description = favorite.description.lowercase(Locale.ROOT)

        return when {
            name == normalized || criteria == normalized -> 0
            name.startsWith(normalized) || criteria.startsWith(normalized) -> 1
            name.contains(normalized) || criteria.contains(normalized) -> 2
            description.contains(normalized) -> 3
            else -> null
        }
    }

    private fun focusMarker(marker: MemberMarker) {
        clearSearchResultOverlay()
        viewModel.onMarkerTapped(marker)
        binding.mapView.controller.setZoom(18.0)
        binding.mapView.controller.animateTo(GeoPoint(marker.latitude, marker.longitude))
    }

    private fun focusFavoriteLocation(favorite: FavoriteLocation) {
        clearSearchResultOverlay()
        dismissMapTransientUi()
        val marker = favoriteMarkerMap[favorite.id]
        val point = GeoPoint(favorite.latitude, favorite.longitude)
        binding.mapView.controller.setZoom(18.0)
        binding.mapView.controller.animateTo(point)
        marker?.showInfoWindow()
    }

    private fun clearSearchResultOverlay() {
        searchResultOverlay?.let { binding.mapView.overlays.remove(it) }
        searchResultOverlay = null
        binding.mapView.invalidate()
    }

    private fun focusLocation(title: String, subtitle: String, point: GeoPoint) {
        if (!binding.mapView.isAttachedToWindow) return

        dismissMapTransientUi()

        searchResultOverlay?.let { binding.mapView.overlays.remove(it) }
        val marker = Marker(binding.mapView).apply {
            position = point
            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
            this.title = title
            snippet = subtitle
        }
        binding.mapView.overlays.add(marker)
        searchResultOverlay = marker

        binding.mapView.controller.setZoom(17.0)
        binding.mapView.controller.animateTo(point)
        binding.mapView.invalidate()
        marker.showInfoWindow()
    }

    private suspend fun geocodeCandidates(query: String, maxResults: Int): List<PlaceCandidate> {
        val normalizedQuery = query.trim()
        if (normalizedQuery.isBlank()) return emptyList()
        val limit = maxResults.coerceAtLeast(1)
        val cacheKey = "${normalizedQuery.lowercase(Locale.ROOT)}|$limit"
        placeSearchCache[cacheKey]?.let { return it }

        val variants = buildLocationQueryVariants(normalizedQuery)
        val curatedResults = buildCuratedPlaceCandidates(normalizedQuery, limit)
        val geocoderResults = mutableListOf<PlaceCandidate>()
        for (variant in variants) {
            geocoderResults += geocoderCandidates(variant, (limit - curatedResults.size).coerceAtLeast(1))
            if (geocoderResults.size >= limit) break
        }

        val remaining = (limit - curatedResults.size - geocoderResults.size).coerceAtLeast(0)
        val nominatimResults = mutableListOf<PlaceCandidate>()
        if (remaining > 0) {
            for (variant in variants) {
                nominatimResults += nominatimCandidates(variant, remaining)
                if (nominatimResults.size >= remaining) break
            }
        }

        val merged = (curatedResults + geocoderResults + nominatimResults)
            .distinctBy { "${it.title.lowercase(Locale.ROOT)}|${it.point.latitude}|${it.point.longitude}" }
            .take(limit)

        placeSearchCache[cacheKey] = merged
        while (placeSearchCache.size > PLACE_SEARCH_CACHE_MAX) {
            val oldestKey = placeSearchCache.keys.firstOrNull() ?: break
            placeSearchCache.remove(oldestKey)
        }
        return merged
    }

    private suspend fun geocoderCandidates(query: String, maxResults: Int): List<PlaceCandidate> {
        if (!Geocoder.isPresent()) return emptyList()
        val appContext = requireContext().applicationContext
        return withContext(Dispatchers.IO) {
            val geocoder = Geocoder(appContext, Locale.getDefault())
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    suspendCancellableCoroutine { cont ->
                        geocoder.getFromLocationName(query, maxResults.coerceAtLeast(1)) { addresses ->
                            val mapped = addresses
                                .mapNotNull { address ->
                                    val line = address.getAddressLine(0).orEmpty().trim()
                                    val title = line.substringBefore(",").ifBlank { address.featureName.orEmpty() }
                                    if (title.isBlank()) return@mapNotNull null
                                    PlaceCandidate(
                                        title = title,
                                        subtitle = line.ifBlank { address.locality.orEmpty().ifBlank { "Pinned location" } },
                                        point = GeoPoint(address.latitude, address.longitude),
                                    )
                                }
                                .distinctBy { "${it.title}-${it.point.latitude}-${it.point.longitude}" }
                            cont.resume(mapped)
                        }
                    }
                } else {
                    @Suppress("DEPRECATION")
                    geocoder.getFromLocationName(query, maxResults.coerceAtLeast(1))
                        ?.mapNotNull { address ->
                            val line = address.getAddressLine(0).orEmpty().trim()
                            val title = line.substringBefore(",").ifBlank { address.featureName.orEmpty() }
                            if (title.isBlank()) return@mapNotNull null
                            PlaceCandidate(
                                title = title,
                                subtitle = line.ifBlank { address.locality.orEmpty().ifBlank { "Pinned location" } },
                                point = GeoPoint(address.latitude, address.longitude),
                            )
                        }
                        ?.distinctBy { "${it.title}-${it.point.latitude}-${it.point.longitude}" }
                        ?: emptyList()
                }
            }.getOrElse { emptyList() }
        }
    }

    private suspend fun nominatimCandidates(query: String, maxResults: Int): List<PlaceCandidate> {
        if (query.isBlank() || maxResults <= 0) return emptyList()
        val packageName = requireContext().packageName
        return withContext(Dispatchers.IO) {
            runCatching {
                val url = NOMINATIM_SEARCH_URL.toHttpUrlOrNull()?.newBuilder()
                    ?.addQueryParameter("q", query)
                    ?.addQueryParameter("format", "jsonv2")
                    ?.addQueryParameter("limit", maxResults.coerceAtLeast(1).toString())
                    ?.addQueryParameter("addressdetails", "1")
                    ?.build()
                    ?: return@runCatching emptyList()

                val request = Request.Builder()
                    .url(url)
                    .header("User-Agent", "$packageName/1.0")
                    .header("Accept-Language", "id,en")
                    .get()
                    .build()

                placeSearchClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@use emptyList()
                    val body = response.body?.string().orEmpty()
                    if (body.isBlank()) return@use emptyList()

                    val arr = JSONArray(body)
                    (0 until arr.length())
                        .mapNotNull { idx ->
                            val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
                            val lat = obj.optString("lat").toDoubleOrNull() ?: return@mapNotNull null
                            val lon = obj.optString("lon").toDoubleOrNull() ?: return@mapNotNull null
                            val displayName = obj.optString("display_name").trim()
                            val title = obj.optString("name").trim()
                                .ifBlank { displayName.substringBefore(",").trim() }
                                .ifBlank { displayName }
                                .ifBlank { return@mapNotNull null }

                            val subtitle = displayName
                                .removePrefix(title)
                                .trimStart(',', ' ')
                                .ifBlank { displayName }
                                .ifBlank { "OpenStreetMap" }

                            PlaceCandidate(
                                title = title,
                                subtitle = subtitle,
                                point = GeoPoint(lat, lon),
                            )
                        }
                        .distinctBy { "${it.title}-${it.point.latitude}-${it.point.longitude}" }
                }
            }.getOrElse { emptyList() }
        }
    }

    private fun buildLocationQueryVariants(query: String): List<String> {
        val normalized = query.trim()
        if (normalized.isBlank()) return emptyList()
        val variants = mutableListOf(normalized)
        when (normalized.lowercase(Locale.ROOT)) {
            "itb" -> variants.add("Institut Teknologi Bandung")
            "itb bandung" -> variants.add("Institut Teknologi Bandung Ganesha")
            "ui" -> variants.add("Universitas Indonesia")
            "its" -> variants.add("Institut Teknologi Sepuluh Nopember")
            "stei" -> variants.add("STEI ITB")
        }
        return variants
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase(Locale.ROOT) }
    }

    private fun buildCuratedPlaceCandidates(query: String, maxResults: Int): List<PlaceCandidate> {
        val normalized = query.trim().lowercase(Locale.ROOT)
        if (normalized.isBlank()) return emptyList()

        return curatedPlaceSeeds
            .asSequence()
            .mapNotNull { seed ->
                scoreCuratedPlace(query, seed)?.let { score ->
                    score to PlaceCandidate(
                        title = seed.title,
                        subtitle = seed.subtitle,
                        point = seed.point,
                        aliases = seed.aliases,
                    )
                }
            }
            .sortedBy { it.first }
            .map { it.second }
            .take(maxResults)
            .toList()
    }

    private fun scoreCuratedPlace(query: String, seed: LocalPlaceSeed): Int? {
        val normalized = query.trim().lowercase(Locale.ROOT)
        val title = seed.title.lowercase(Locale.ROOT)
        val subtitle = seed.subtitle.lowercase(Locale.ROOT)
        return when {
            seed.aliases.any { it.equals(normalized, ignoreCase = true) } -> 0
            title == normalized -> 1
            title.startsWith(normalized) -> 2
            seed.aliases.any { it.startsWith(normalized) } -> 3
            title.contains(normalized) -> 4
            subtitle.contains(normalized) || seed.aliases.any { it.contains(normalized) } -> 5
            else -> null
        }
    }

    private fun addRecentQuery(rawQuery: String) {
        val query = rawQuery.trim()
        if (query.isBlank()) return
        recentQueries.removeAll { it.equals(query, ignoreCase = true) }
        recentQueries.add(0, query)
        if (recentQueries.size > SEARCH_RECENTS_MAX) {
            recentQueries.subList(SEARCH_RECENTS_MAX, recentQueries.size).clear()
        }
        persistRecentQueries()
    }

    private fun loadRecentQueries(): List<String> {
        val raw = searchPrefs.getString(SEARCH_RECENTS_KEY, "").orEmpty()
        if (raw.isBlank()) return emptyList()
        return raw.split('\n')
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase(Locale.ROOT) }
            .take(SEARCH_RECENTS_MAX)
    }

    private fun persistRecentQueries() {
        searchPrefs.edit()
            .putString(SEARCH_RECENTS_KEY, recentQueries.joinToString("\n"))
            .apply()
    }

    private fun buildFavoriteMarkerIcon() =
        AppCompatResources.getDrawable(requireContext(), R.drawable.ic_favorite_pin)?.mutate()

    private fun buildFavoriteInfoWindow(mapView: MapView) = object : InfoWindow(R.layout.view_favorite_marker_info, mapView) {
        override fun onOpen(item: Any?) {
            val marker = item as? Marker ?: return
            mView.findViewById<TextView>(R.id.tvFavoriteInfoTitle)?.text = marker.title.orEmpty()
            mView.findViewById<TextView>(R.id.tvFavoriteInfoSubtitle)?.text = marker.snippet.orEmpty()
        }

        override fun onClose() = Unit
    }

    private fun startLongPressProgress(x: Float, y: Float) {
        val bubble = binding.holdProgressBubble
        val indicator = binding.holdProgressIndicator

        longPressAnimator?.cancel()
        indicator.progress = 0
        bubble.visibility = View.VISIBLE

        bubble.post {
            val maxX = (binding.mapRootLayout.width - bubble.width - 16).coerceAtLeast(16)
            val maxY = (binding.mapRootLayout.height - bubble.height - 16).coerceAtLeast(16)
            bubble.translationX = (x - bubble.width / 2f).coerceIn(16f, maxX.toFloat())
            bubble.translationY = (y - bubble.height - 28f).coerceIn(16f, maxY.toFloat())
        }

        longPressAnimator = ValueAnimator.ofInt(0, 100).apply {
            duration = LONG_PRESS_DURATION_MS
            interpolator = LinearInterpolator()
            addUpdateListener { animation ->
                indicator.progress = animation.animatedValue as Int
            }
            start()
        }
    }

    private fun stopLongPressProgress() {
        longPressAnimator?.cancel()
        longPressAnimator = null
        if (_binding != null) {
            binding.holdProgressIndicator.progress = 0
            binding.holdProgressBubble.visibility = View.GONE
        }
    }

    private fun buildFavoriteSubtitle(favorite: FavoriteLocation): String {
        val parts = listOf(favorite.criteria, favorite.description).filter { it.isNotBlank() }
        return parts.joinToString(" | ")
    }

    private fun showFavoriteLocationsDialog() {
        val initialFavorites = viewModel.uiState.value.favoriteLocations
        if (initialFavorites.isEmpty()) {
            Toast.makeText(requireContext(), "Belum ada bookmarked location.", Toast.LENGTH_SHORT).show()
            return
        }

        val dialogView = layoutInflater.inflate(R.layout.dialog_bookmarked_locations, null)
        val filterInput = dialogView.findViewById<MaterialAutoCompleteTextView>(R.id.inputBookmarkFilter)
        val listView = dialogView.findViewById<ListView>(R.id.listBookmarkedLocations)
        val emptyState = dialogView.findViewById<TextView>(R.id.tvBookmarkEmptyState)

        val filterOptions = listOf("Semua kategori") + favoriteCategoryOptions
        filterInput.setAdapter(
            ArrayAdapter(
                requireContext(),
                R.layout.item_favorite_category_option,
                filterOptions
            )
        )
        filterInput.setSimpleItems(filterOptions.toTypedArray())
        filterInput.setText(filterOptions.first(), false)

        var allFavorites = initialFavorites.toMutableList()
        var selectedCategory = filterOptions.first()
        var favoritesObserverJob: Job? = null

        val adapter = object : ArrayAdapter<FavoriteLocation>(
            requireContext(),
            R.layout.item_bookmarked_location,
            ArrayList<FavoriteLocation>()
        ) {
            override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                val row = convertView ?: layoutInflater.inflate(R.layout.item_bookmarked_location, parent, false)
                val item = getItem(position) ?: return row
                row.findViewById<TextView>(R.id.tvBookmarkCategory).text = item.criteria
                row.findViewById<TextView>(R.id.tvBookmarkName).text = item.name
                row.findViewById<TextView>(R.id.tvBookmarkDescription).text = item.description
                row.findViewById<ImageButton>(R.id.btnEditBookmark).setOnClickListener {
                    showAddFavoriteDialog(
                        point = GeoPoint(item.latitude, item.longitude),
                        existingFavorite = item
                    )
                }
                row.findViewById<ImageButton>(R.id.btnDeleteBookmark).setOnClickListener {
                    val confirmDialog = MaterialAlertDialogBuilder(requireContext())
                        .setTitle("Hapus bookmark")
                        .setMessage("Hapus ${item.name} dari bookmarked locations?")
                        .setNegativeButton("Batal", null)
                        .setPositiveButton("Hapus") { _, _ ->
                            allFavorites.removeAll { favorite -> favorite.id == item.id }
                            viewModel.removeFavoriteLocation(item.id)
                            renderBookmarkList(
                                allFavorites = allFavorites,
                                selectedCategory = selectedCategory,
                                filterAllLabel = filterOptions.first(),
                                adapter = this,
                                listView = listView,
                                emptyState = emptyState
                            )
                        }
                        .create()
                    confirmDialog.show()
                    confirmDialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_NEGATIVE)
                        ?.setTextColor(ContextCompat.getColor(requireContext(), R.color.chip_selected_bg))
                    confirmDialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE)
                        ?.setTextColor(ContextCompat.getColor(requireContext(), R.color.chip_selected_bg))
                }
                return row
            }
        }

        listView.adapter = adapter
        renderBookmarkList(
            allFavorites = allFavorites,
            selectedCategory = selectedCategory,
            filterAllLabel = filterOptions.first(),
            adapter = adapter,
            listView = listView,
            emptyState = emptyState
        )

        val dialog = MaterialAlertDialogBuilder(requireContext())
            .setTitle("Bookmarked Locations")
            .setView(dialogView)
            .setNegativeButton("Tutup", null)
            .create()

        dialog.setOnDismissListener {
            favoritesObserverJob?.cancel()
        }

        listView.setOnItemClickListener { _, _, position, _ ->
            adapter.getItem(position)?.let {
                focusFavoriteLocation(it)
                dialog.dismiss()
            }
        }

        filterInput.setOnItemClickListener { _, _, position, _ ->
            selectedCategory = filterOptions[position]
            renderBookmarkList(
                allFavorites = allFavorites,
                selectedCategory = selectedCategory,
                filterAllLabel = filterOptions.first(),
                adapter = adapter,
                listView = listView,
                emptyState = emptyState
            )
        }

        dialog.show()
        dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_NEGATIVE)
            ?.setTextColor(ContextCompat.getColor(requireContext(), R.color.chip_selected_bg))

        favoritesObserverJob = viewLifecycleOwner.lifecycleScope.launch {
            viewModel.uiState
                .map { it.favoriteLocations }
                .distinctUntilChanged()
                .collect { favorites ->
                    allFavorites = favorites.toMutableList()
                    renderBookmarkList(
                        allFavorites = allFavorites,
                        selectedCategory = selectedCategory,
                        filterAllLabel = filterOptions.first(),
                        adapter = adapter,
                        listView = listView,
                        emptyState = emptyState
                    )
                }
        }
    }

    private fun renderBookmarkList(
        allFavorites: List<FavoriteLocation>,
        selectedCategory: String,
        filterAllLabel: String,
        adapter: ArrayAdapter<FavoriteLocation>,
        listView: ListView,
        emptyState: TextView,
    ) {
        val filtered = if (selectedCategory == filterAllLabel) {
            allFavorites
        } else {
            allFavorites.filter { it.criteria.equals(selectedCategory, ignoreCase = true) }
        }

        if (filtered.isEmpty()) {
            adapter.clear()
            adapter.notifyDataSetChanged()
            emptyState.visibility = View.VISIBLE
            listView.visibility = View.GONE
            return
        }

        adapter.clear()
        adapter.addAll(filtered)
        adapter.notifyDataSetChanged()

        emptyState.visibility = View.GONE
        listView.visibility = View.VISIBLE
    }

    private fun showAddFavoriteDialog(point: GeoPoint, existingFavorite: FavoriteLocation? = null) {
        val dialogView = layoutInflater.inflate(R.layout.dialog_add_favorite_location, null)
        val categoryLayout = dialogView.findViewById<TextInputLayout>(R.id.layoutFavoriteCategory)
        val nameLayout = dialogView.findViewById<TextInputLayout>(R.id.layoutFavoriteName)
        val descriptionLayout = dialogView.findViewById<TextInputLayout>(R.id.layoutFavoriteDescription)
        val categoryInput = dialogView.findViewById<MaterialAutoCompleteTextView>(R.id.inputFavoriteCategory)
        val nameInput = dialogView.findViewById<TextInputEditText>(R.id.inputFavoriteName)
        val descriptionInput = dialogView.findViewById<TextInputEditText>(R.id.inputFavoriteDescription)

        categoryInput.setAdapter(
            ArrayAdapter(
                requireContext(),
                R.layout.item_favorite_category_option,
                favoriteCategoryOptions
            )
        )
        categoryInput.setSimpleItems(favoriteCategoryOptions.toTypedArray())
        categoryInput.inputType = EditorInfo.TYPE_NULL
        categoryInput.keyListener = null
        existingFavorite?.let { favorite ->
            categoryInput.setText(favorite.criteria, false)
            nameInput.setText(favorite.name)
            descriptionInput.setText(favorite.description)
        }

        val dialog = MaterialAlertDialogBuilder(requireContext())
            .setTitle(if (existingFavorite == null) "Tambah Favorite Location" else "Edit Favorite Location")
            .setView(dialogView)
            .setNegativeButton("Batal", null)
            .setPositiveButton(if (existingFavorite == null) "Simpan" else "Update", null)
            .create()

        dialog.setOnShowListener {
            dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_NEGATIVE)
                ?.setTextColor(ContextCompat.getColor(requireContext(), R.color.chip_selected_bg))
            dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE)
                ?.setTextColor(ContextCompat.getColor(requireContext(), R.color.chip_selected_bg))
            dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                categoryLayout.error = null
                nameLayout.error = null
                descriptionLayout.error = null

                val category = sanitizeSingleLineInput(
                    categoryInput.text?.toString().orEmpty(),
                    MAX_FAVORITE_NAME_LENGTH
                )
                val name = sanitizeSingleLineInput(
                    nameInput.text?.toString().orEmpty(),
                    MAX_FAVORITE_NAME_LENGTH
                )
                val description = sanitizeMultilineInput(
                    descriptionInput.text?.toString().orEmpty(),
                    MAX_FAVORITE_DESCRIPTION_LENGTH
                )

                when {
                    existingFavorite == null &&
                        viewModel.uiState.value.favoriteLocations.size >= MAX_FAVORITE_LOCATIONS -> {
                        Toast.makeText(
                            requireContext(),
                            "Maksimum favorite location adalah $MAX_FAVORITE_LOCATIONS tempat. Hapus salah satu bookmark terlebih dahulu.",
                            Toast.LENGTH_SHORT
                        ).show()
                        dialog.dismiss()
                    }
                    category.isBlank() -> categoryLayout.error = "Kategori wajib dipilih"
                    category !in favoriteCategoryOptions -> categoryLayout.error = "Pilih kategori dari daftar"
                    name.isBlank() -> nameLayout.error = "Nama tempat wajib diisi"
                    description.isBlank() -> descriptionLayout.error = "Deskripsi wajib diisi"
                    else -> {
                        if (existingFavorite == null) {
                            viewModel.addFavoriteLocation(
                                criteria = category,
                                name = name,
                                description = description,
                                latitude = point.latitude,
                                longitude = point.longitude,
                            )
                            Toast.makeText(requireContext(), "Favorite location disimpan.", Toast.LENGTH_SHORT).show()
                        } else {
                            viewModel.updateFavoriteLocation(
                                id = existingFavorite.id,
                                criteria = category,
                                name = name,
                                description = description,
                                latitude = point.latitude,
                                longitude = point.longitude,
                            )
                            Toast.makeText(requireContext(), "Favorite location diperbarui.", Toast.LENGTH_SHORT).show()
                        }
                        dialog.dismiss()
                    }
                }
            }
        }

        dialog.show()
    }

    private fun cancelPendingLongPress() {
        pendingLongPress?.let { longPressHandler.removeCallbacks(it) }
        pendingLongPressProgress?.let { longPressHandler.removeCallbacks(it) }
        pendingLongPress = null
        pendingLongPressProgress = null
        touchDownPoint = null
        stopLongPressProgress()
    }

    private fun sanitizeSingleLineInput(raw: String, maxLength: Int): String {
        return raw
            .replace(Regex("[\\p{Cntrl}]"), " ")
            .replace(Regex("[<>\"`\\\\]"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(maxLength)
            .trim()
    }

    private fun sanitizeMultilineInput(raw: String, maxLength: Int): String {
        val normalized = raw
            .replace(Regex("[\\p{Cntrl}&&[^\\n]]"), " ")
            .replace(Regex("[<>\"`\\\\]"), "")
            .lines()
            .joinToString("\n") { it.replace(Regex("\\s+"), " ").trim() }
            .replace(Regex("\\n{3,}"), "\n\n")
            .trim()

        return normalized.take(maxLength).trim()
    }

    private fun styleFamilyChip(chip: Chip, selected: Boolean) {
        chip.setChipBackgroundColorResource(
            if (selected) R.color.chip_selected_bg else R.color.chip_default_bg
        )
        chip.setTextColor(
            if (selected) Color.WHITE
            else ContextCompat.getColor(requireContext(), R.color.text_primary)
        )
    }
    


}

private fun ImageView.loadProfileImage(rawUrl: String?) {
    val resolvedUrl = rawUrl?.trim().orEmpty().toAbsoluteImageUrl()
    if (resolvedUrl.isBlank()) {
        tag = null
        visibility = View.GONE
        setImageDrawable(null)
        return
    }
    if (tag == resolvedUrl) {
        visibility = View.VISIBLE
        return
    }

    tag = resolvedUrl
    visibility = View.VISIBLE
    setImageDrawable(null)

    Thread {
        val bitmap = runCatching {
            val connection = URL(resolvedUrl).openConnection().apply {
                connectTimeout = 5_000
                readTimeout = 5_000
            }
            connection.getInputStream().use { input ->
                BitmapFactory.decodeStream(input)
            }
        }.getOrNull()

        post {
            if (tag == resolvedUrl && bitmap != null) {
                setImageBitmap(bitmap)
                visibility = View.VISIBLE
            } else if (tag == resolvedUrl) {
                visibility = View.GONE
            }
        }
    }.start()
}

private fun String.toAbsoluteImageUrl(): String {
    if (isBlank()) return ""
    return if (startsWith("https://")) {
        this
    } else if (startsWith("http://")) {
        ""
    } else {
        "https://mad.labpro.hmif.dev${if (startsWith("/")) this else "/$this"}"
    }
}

private fun String?.withCacheBust(version: String?): String? {
    val raw = this?.trim().orEmpty()
    val safeVersion = version?.trim().orEmpty()
    if (raw.isBlank() || safeVersion.isBlank()) return this
    val separator = if (raw.contains("?")) "&" else "?"
    return "$raw${separator}v=$safeVersion"
}
