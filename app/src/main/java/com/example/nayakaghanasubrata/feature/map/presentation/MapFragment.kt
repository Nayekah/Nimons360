package com.example.nayakaghanasubrata.feature.map.presentation

import android.animation.ValueAnimator
import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration as AndroidConfiguration
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.PointF
import android.location.Geocoder
import android.net.Uri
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
import android.view.Gravity
import android.view.inputmethod.EditorInfo
import android.view.animation.AnimationUtils
import android.view.animation.LinearInterpolator
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.content.res.AppCompatResources
import androidx.coordinatorlayout.widget.CoordinatorLayout
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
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
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.card.MaterialCardView
import com.google.android.material.textfield.TextInputLayout
import com.google.android.material.textfield.TextInputEditText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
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
import java.io.File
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
    private val markedLocationMarkerMap = mutableMapOf<Long, Marker>()
    private var selfMarkerOverlay: MemberMarkerOverlay? = null
    private var searchResultOverlay: Marker? = null
    private var currentPhotoUri: Uri? = null
    private var currentPhotoPath: String? = null
    private var activePhotoContainer: LinearLayout? = null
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
        private const val MAX_MARKED_NAME_LENGTH = 60
        private const val MAX_MARKED_DESCRIPTION_LENGTH = 240
        private const val RECENTER_MIN_ZOOM_LEVEL = 18.0
    }

    private sealed class SearchSuggestion {
        data class Member(val marker: MemberMarker) : SearchSuggestion()
        data class Marked(val location: MarkedLocation) : SearchSuggestion()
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

    private val pickImages = registerForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
        val name = viewModel.draftName.ifBlank { "marked_location" }
        uris.forEach { uri ->
            runCatching { copyUriToInternalStorage(requireContext(), uri, name) }
                .onSuccess { path -> viewModel.draftPhotoPaths.add(path) }
                .onFailure { Toast.makeText(requireContext(), "Gagal menyalin foto.", Toast.LENGTH_SHORT).show() }
        }
        renderDraftPhotos(activePhotoContainer)
    }

    private val takePicture = registerForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        val path = currentPhotoPath
        if (success && path != null) {
            viewModel.draftPhotoPaths.add(path)
            renderDraftPhotos(activePhotoContainer)
        } else if (path != null) {
            File(path).delete()
        }
        currentPhotoUri = null
        currentPhotoPath = null
    }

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
        markedLocationMarkerMap.clear()
        selfMarkerOverlay = null
        searchResultOverlay = null
        activePhotoContainer = null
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

        binding.root.findViewById<View>(R.id.userInfoScroll)?.setOnTouchListener { view, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN,
                MotionEvent.ACTION_MOVE -> view.parent.requestDisallowInterceptTouchEvent(true)
                MotionEvent.ACTION_UP,
                MotionEvent.ACTION_CANCEL -> view.parent.requestDisallowInterceptTouchEvent(false)
            }
            false
        }

        binding.btnSendGreeting.setOnClickListener {
            val marker = viewModel.uiState.value.selectedMarker ?: return@setOnClickListener
            val message = defaultGreetingFor(marker.fullName)
            viewModel.sendGreetingToSelectedMarker(message)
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

        binding.btnShareStory.setOnClickListener {
            shareToInstagramStory(requireContext(), captureMapView(binding.mapView))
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
                        val geo = mapView.projection.fromPixels(x.roundToInt(), y.roundToInt())
                        mapView.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                        showMarkLocationSheet(GeoPoint(geo.latitude, geo.longitude))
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

        updateMarkedLocationMarkers(state, mapView)
        updateCurrentUserMarker(state, mapView)
        mapView.invalidate()
    }

    private fun shouldShowMarker(marker: MemberMarker, state: MapUiState): Boolean {
        if (state.selectedFamilyId == 0) return true
        return state.memberFamilyIds[marker.userId]?.contains(state.selectedFamilyId) == true
    }

    private fun updateMarkedLocationMarkers(state: MapUiState, mapView: MapView) {
        val overlays = mapView.overlays
        val visibleIds = state.markedLocations.map { it.id }.toSet()
        val toRemove = markedLocationMarkerMap.keys - visibleIds

        toRemove.forEach { id ->
            markedLocationMarkerMap[id]?.let { overlays.remove(it) }
            markedLocationMarkerMap.remove(id)
        }

        state.markedLocations.forEach { location ->
            markedLocationMarkerMap[location.id]?.let { overlays.remove(it) }
            val marker = Marker(mapView).apply {
                position = GeoPoint(location.latitude, location.longitude)
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                title = location.name
                snippet = location.description
                icon = buildMarkedLocationMarkerIcon()
                relatedObject = location.id
                setOnMarkerClickListener { clickedMarker, _ ->
                    dismissMapTransientUi()
                    val id = clickedMarker.relatedObject as? Long ?: location.id
                    viewModel.uiState.value.markedLocations.firstOrNull { it.id == id }?.let { markedLocation ->
                        showMarkedLocationDetailSheet(markedLocation)
                    }
                    true
                }
            }
            overlays.add(marker)
            markedLocationMarkerMap[location.id] = marker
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

    private fun applyLandscapeSheetLayout(sheet: BottomSheetDialog, sheetView: View) {
        if (resources.configuration.orientation != AndroidConfiguration.ORIENTATION_LANDSCAPE) return

        val bottomSheet = sheet.findViewById<FrameLayout>(com.google.android.material.R.id.design_bottom_sheet)
            ?: return
        val metrics = resources.displayMetrics
        val sheetWidth = minOf(dp(420), metrics.widthPixels - dp(32))
        val sheetHeight = metrics.heightPixels - dp(24)

        sheetView.layoutParams = FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT,
        )

        bottomSheet.setBackgroundColor(Color.TRANSPARENT)
        bottomSheet.layoutParams = bottomSheet.layoutParams.apply {
            width = sheetWidth
            height = sheetHeight
            if (this is CoordinatorLayout.LayoutParams) {
                gravity = Gravity.START or Gravity.BOTTOM
                marginStart = dp(16)
                bottomMargin = dp(12)
            }
        }

        BottomSheetBehavior.from(bottomSheet).apply {
            skipCollapsed = true
            peekHeight = sheetHeight
            state = BottomSheetBehavior.STATE_EXPANDED
        }
    }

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

            val markedSuggestions = state.markedLocations
                .asSequence()
                .mapNotNull { location ->
                    scoreMarkedLocationMatch(query, location)?.let { score ->
                        score to SearchSuggestion.Marked(location)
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
                (markedSuggestions + memberSuggestions + placeSuggestions + recentSuggestions)
                    .distinctBy { suggestionLabel(it) }
                    .take(8)
            )
        }
    }

    private fun buildDefaultSuggestions(state: MapUiState): List<SearchSuggestion> {
        val recentSuggestions = recentQueries.map { SearchSuggestion.Recent(it) }
        val markedSuggestions = state.markedLocations
            .take(3)
            .map { SearchSuggestion.Marked(it) }
        val memberSuggestions = buildSearchableMembers(state, onlyVisible = true)
            .take(4)
            .map { SearchSuggestion.Member(it) }

        return (markedSuggestions + recentSuggestions + memberSuggestions)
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
            is SearchSuggestion.Marked -> {
                binding.searchBar.setText(suggestion.location.name, false)
                performMapSearch(suggestion.location.name, fromSuggestion = suggestion)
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

            is SearchSuggestion.Marked -> {
                "${suggestion.location.name} - Marked location"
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
                    is SearchSuggestion.Marked -> {
                        focusMarkedLocation(fromSuggestion.location)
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
            val markedMatch = findBestMarkedLocationMatch(query, state.markedLocations)
            if (markedMatch != null) {
                focusMarkedLocation(markedMatch)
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

    private fun findBestMarkedLocationMatch(query: String, locations: List<MarkedLocation>): MarkedLocation? {
        return locations
            .asSequence()
            .mapNotNull { location -> scoreMarkedLocationMatch(query, location)?.let { score -> score to location } }
            .sortedBy { it.first }
            .map { it.second }
            .firstOrNull()
    }

    private fun scoreMarkedLocationMatch(query: String, location: MarkedLocation): Int? {
        val normalized = query.trim().lowercase(Locale.ROOT)
        if (normalized.isBlank()) return null
        val name = location.name.lowercase(Locale.ROOT)
        val description = location.description.lowercase(Locale.ROOT)

        return when {
            name == normalized -> 0
            name.startsWith(normalized) -> 1
            name.contains(normalized) -> 2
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

    private fun focusMarkedLocation(location: MarkedLocation) {
        clearSearchResultOverlay()
        dismissMapTransientUi()
        val point = GeoPoint(location.latitude, location.longitude)
        binding.mapView.controller.setZoom(18.0)
        binding.mapView.controller.animateTo(point)
        showMarkedLocationDetailSheet(location)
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

    private fun buildMarkedLocationMarkerIcon() =
        AppCompatResources.getDrawable(requireContext(), R.drawable.ic_favorite_pin)?.mutate()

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

    private fun showMarkedLocationsDialog() {
        val locations = viewModel.uiState.value.markedLocations
        if (locations.isEmpty()) {
            Toast.makeText(requireContext(), "Belum ada marked location.", Toast.LENGTH_SHORT).show()
            return
        }

        val listView = ListView(requireContext()).apply {
            divider = null
            dividerHeight = dp(8)
            overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
            setPadding(dp(16), dp(8), dp(16), dp(8))
        }
        val adapter = object : ArrayAdapter<MarkedLocation>(requireContext(), android.R.layout.simple_list_item_2, locations) {
            override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                val row = super.getView(position, convertView, parent)
                val item = getItem(position) ?: return row
                row.findViewById<TextView>(android.R.id.text1)?.text = item.name
                row.findViewById<TextView>(android.R.id.text2)?.text = item.description
                return row
            }
        }
        listView.adapter = adapter

        val dialog = MaterialAlertDialogBuilder(requireContext())
            .setTitle("Marked Locations")
            .setView(listView)
            .setNegativeButton("Tutup", null)
            .create()
        listView.setOnItemClickListener { _, _, position, _ ->
            adapter.getItem(position)?.let { location ->
                focusMarkedLocation(location)
                dialog.dismiss()
            }
        }
        dialog.show()
    }

    private fun showMarkLocationSheet(point: GeoPoint, existingLocation: MarkedLocation? = null) {
        if (existingLocation == null && viewModel.draftLat == null) {
            viewModel.clearMarkDraft()
            viewModel.draftLat = point.latitude
            viewModel.draftLng = point.longitude
        }
        existingLocation?.let { location ->
            viewModel.draftName = location.name
            viewModel.draftDescription = location.description
            viewModel.draftLat = location.latitude
            viewModel.draftLng = location.longitude
            viewLifecycleOwner.lifecycleScope.launch {
                viewModel.draftPhotoPaths.clear()
                viewModel.draftPhotoPaths.addAll(viewModel.getPhotosForLocation(location.id).map { it.filePath })
                renderDraftPhotos(activePhotoContainer)
            }
        }

        val sheet = BottomSheetDialog(requireContext())
        val sheetView = layoutInflater.inflate(R.layout.bottom_sheet_mark_location, null)
        val nameLayout = sheetView.findViewById<TextInputLayout>(R.id.layoutMarkedName)
        val descriptionLayout = sheetView.findViewById<TextInputLayout>(R.id.layoutMarkedDescription)
        val latLayout = sheetView.findViewById<TextInputLayout>(R.id.layoutMarkedLatitude)
        val lngLayout = sheetView.findViewById<TextInputLayout>(R.id.layoutMarkedLongitude)
        val latInput = sheetView.findViewById<TextInputEditText>(R.id.inputMarkedLatitude)
        val lngInput = sheetView.findViewById<TextInputEditText>(R.id.inputMarkedLongitude)
        val nameInput = sheetView.findViewById<TextInputEditText>(R.id.inputMarkedName)
        val descriptionInput = sheetView.findViewById<TextInputEditText>(R.id.inputMarkedDescription)
        val photoContainer = sheetView.findViewById<LinearLayout>(R.id.markedPhotoContainer)
        val currentLocationButton = sheetView.findViewById<Button>(R.id.btnUseCurrentLocation)
        activePhotoContainer = photoContainer

        latInput.setText("%.6f".format(Locale.US, viewModel.draftLat ?: point.latitude))
        lngInput.setText("%.6f".format(Locale.US, viewModel.draftLng ?: point.longitude))
        nameInput.setText(viewModel.draftName)
        descriptionInput.setText(viewModel.draftDescription)
        renderDraftPhotos(photoContainer)

        nameInput.addTextChangedListener(simpleAfterTextChanged { viewModel.draftName = it })
        descriptionInput.addTextChangedListener(simpleAfterTextChanged { viewModel.draftDescription = it })
        latInput.addTextChangedListener(simpleAfterTextChanged { viewModel.draftLat = it.toDoubleOrNull() })
        lngInput.addTextChangedListener(simpleAfterTextChanged { viewModel.draftLng = it.toDoubleOrNull() })

        sheetView.findViewById<ImageButton>(R.id.btnCloseMarkLocation).setOnClickListener {
            sheet.dismiss()
        }
        currentLocationButton.setOnClickListener {
            if (!hasLocationPermission()) {
                Toast.makeText(requireContext(), "Izin lokasi belum tersedia.", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            fusedLocationClient.lastLocation.addOnSuccessListener { location ->
                if (location == null) {
                    Toast.makeText(requireContext(), "Lokasi saat ini belum tersedia.", Toast.LENGTH_SHORT).show()
                    return@addOnSuccessListener
                }
                viewModel.draftLat = location.latitude
                viewModel.draftLng = location.longitude
                latInput.setText("%.6f".format(Locale.US, location.latitude))
                lngInput.setText("%.6f".format(Locale.US, location.longitude))
                currentLocationButton.text = "✓ Current location applied"
                currentLocationButton.setTextColor(Color.parseColor("#388E3C"))
                currentLocationButton.setBackgroundResource(R.drawable.bg_mark_chip_green)
                latInput.setTextColor(Color.parseColor("#1565C0"))
                lngInput.setTextColor(Color.parseColor("#1565C0"))
                latLayout.setBoxStrokeColor(Color.parseColor("#1565C0"))
                lngLayout.setBoxStrokeColor(Color.parseColor("#1565C0"))
            }
        }
        sheetView.findViewById<Button>(R.id.btnPickGallery).setOnClickListener { pickImages.launch("image/*") }
        sheetView.findViewById<Button>(R.id.btnTakeCamera).setOnClickListener { launchCameraForMarkedPhoto() }
        sheetView.findViewById<Button>(R.id.btnCancelMarkedLocation).setOnClickListener {
            if (existingLocation == null) {
                viewModel.draftPhotoPaths.forEach { path -> File(path).delete() }
                viewModel.clearMarkDraft()
            }
            sheet.dismiss()
        }
        sheetView.findViewById<Button>(R.id.btnSaveMarkedLocation).setOnClickListener {
            nameLayout.error = null
            descriptionLayout.error = null

            val name = sanitizeSingleLineInput(nameInput.text?.toString().orEmpty(), MAX_MARKED_NAME_LENGTH)
            val description = sanitizeMultilineInput(descriptionInput.text?.toString().orEmpty(), MAX_MARKED_DESCRIPTION_LENGTH)
            val lat = latInput.text?.toString()?.toDoubleOrNull()
            val lng = lngInput.text?.toString()?.toDoubleOrNull()

            when {
                name.isBlank() -> nameLayout.error = "Nama wajib diisi"
                description.isBlank() -> descriptionLayout.error = "Deskripsi wajib diisi"
                lat == null || lng == null -> Toast.makeText(requireContext(), "Koordinat tidak valid.", Toast.LENGTH_SHORT).show()
                else -> {
                    if (existingLocation == null) {
                        viewModel.addMarkedLocation(name, description, lat, lng, viewModel.draftPhotoPaths)
                        Toast.makeText(requireContext(), "Marked location disimpan.", Toast.LENGTH_SHORT).show()
                    } else {
                        viewModel.updateMarkedLocation(
                            id = existingLocation.id,
                            name = name,
                            description = description,
                            latitude = lat,
                            longitude = lng,
                            createdAt = existingLocation.createdAt,
                            photoPaths = viewModel.draftPhotoPaths,
                        )
                        Toast.makeText(requireContext(), "Marked location diperbarui.", Toast.LENGTH_SHORT).show()
                    }
                    activePhotoContainer = null
                    sheet.dismiss()
                }
            }
        }

        sheet.setOnDismissListener { activePhotoContainer = null }
        sheet.setContentView(sheetView)
        sheet.show()
        sheet.window?.setBackgroundDrawableResource(android.R.color.transparent)
        applyLandscapeSheetLayout(sheet, sheetView)
    }

    private fun showMarkedLocationDetailSheet(location: MarkedLocation) {
        val sheet = BottomSheetDialog(requireContext())
        val sheetView = layoutInflater.inflate(R.layout.bottom_sheet_marked_location_detail, null)
        sheetView.findViewById<TextView>(R.id.tvMarkedDetailName).text = location.name
        sheetView.findViewById<TextView>(R.id.tvMarkedDetailDescription).text = location.description
        sheetView.findViewById<TextView>(R.id.tvMarkedDetailCoordinates).text =
            "📍 %.6f, %.6f".format(Locale.US, location.latitude, location.longitude)

        val photoContainer = sheetView.findViewById<LinearLayout>(R.id.markedDetailPhotoContainer)
        viewLifecycleOwner.lifecycleScope.launch {
            renderPhotoPaths(photoContainer, viewModel.getPhotosForLocation(location.id).map { it.filePath }, removable = false)
        }

        sheetView.findViewById<Button>(R.id.btnNavigateMarkedLocation).setOnClickListener {
            openGoogleMapsNavigation(requireContext(), location.latitude, location.longitude, location.name)
        }
        sheetView.findViewById<ImageButton>(R.id.btnCloseMarkedDetail).setOnClickListener {
            sheet.dismiss()
        }
        sheetView.findViewById<Button>(R.id.btnEditMarkedLocation).setOnClickListener {
            sheet.dismiss()
            showMarkLocationSheet(GeoPoint(location.latitude, location.longitude), location)
        }
        sheetView.findViewById<Button>(R.id.btnDeleteMarkedLocation).setOnClickListener {
            MaterialAlertDialogBuilder(requireContext())
                .setTitle("Hapus marked location")
                .setMessage("Hapus ${location.name} beserta semua fotonya?")
                .setNegativeButton("Batal", null)
                .setPositiveButton("Hapus") { _, _ ->
                    viewModel.removeMarkedLocation(location)
                    sheet.dismiss()
                }
                .show()
        }
        sheet.setContentView(sheetView)
        sheet.show()
        sheet.window?.setBackgroundDrawableResource(android.R.color.transparent)
        applyLandscapeSheetLayout(sheet, sheetView)
    }

    private fun simpleAfterTextChanged(onChanged: (String) -> Unit) = object : TextWatcher {
        override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
        override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
        override fun afterTextChanged(s: Editable?) = onChanged(s?.toString().orEmpty())
    }

    private fun renderDraftPhotos(container: LinearLayout?) {
        renderPhotoPaths(container, viewModel.draftPhotoPaths, removable = true)
    }

    private fun renderPhotoPaths(container: LinearLayout?, paths: List<String>, removable: Boolean) {
        container ?: return
        container.removeAllViews()
        if (paths.isEmpty()) {
            container.addView(TextView(requireContext()).apply {
                text = "Belum ada foto."
                setTextColor(ContextCompat.getColor(requireContext(), R.color.text_secondary))
                textSize = 13f
            })
            return
        }

        paths.forEach { path ->
            val frame = MaterialCardView(requireContext()).apply {
                layoutParams = LinearLayout.LayoutParams(dp(80), dp(80)).apply { marginEnd = dp(8) }
                radius = dp(8).toFloat()
                cardElevation = 0f
                preventCornerOverlap = false
            }
            frame.addView(ImageView(requireContext()).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                )
                scaleType = ImageView.ScaleType.CENTER_CROP
                setImageURI(Uri.fromFile(File(path)))
                contentDescription = "Marked location photo"
            })
            if (removable) {
                frame.addView(TextView(requireContext()).apply {
                    text = "x"
                    gravity = android.view.Gravity.CENTER
                    textSize = 16f
                    setTextColor(Color.WHITE)
                    setBackgroundColor(Color.parseColor("#99000000"))
                    layoutParams = android.widget.FrameLayout.LayoutParams(
                        dp(32),
                        dp(32),
                        android.view.Gravity.TOP or android.view.Gravity.END,
                    )
                    setOnClickListener {
                        viewModel.draftPhotoPaths.remove(path)
                        renderDraftPhotos(container)
                    }
                })
            }
            container.addView(frame)
        }
    }

    private fun launchCameraForMarkedPhoto() {
        val dir = File(requireContext().filesDir, "marked_location_photos")
        dir.mkdirs()
        val safeName = viewModel.draftName.ifBlank { "marked_location" }
            .replace(Regex("[^A-Za-z0-9_-]"), "_")
            .take(40)
        val file = File(dir, "${safeName}_${System.currentTimeMillis()}.jpg")
        currentPhotoPath = file.absolutePath
        currentPhotoUri = FileProvider.getUriForFile(
            requireContext(),
            "${requireContext().packageName}.fileprovider",
            file,
        )
        currentPhotoUri?.let { takePicture.launch(it) }
    }

    private fun copyUriToInternalStorage(context: Context, uri: Uri, locationName: String): String {
        val dir = File(context.filesDir, "marked_location_photos")
        dir.mkdirs()
        val safeName = locationName.ifBlank { "marked_location" }
            .replace(Regex("[^A-Za-z0-9_-]"), "_")
            .take(40)
        val file = File(dir, "${safeName}_${System.currentTimeMillis()}.jpg")
        context.contentResolver.openInputStream(uri)?.use { input ->
            file.outputStream().use { output -> input.copyTo(output) }
        }
        return file.absolutePath
    }

    private fun openGoogleMapsNavigation(context: Context, lat: Double, lng: Double, name: String) {
        val uri = Uri.parse("google.navigation:q=$lat,$lng&label=${Uri.encode(name)}")
        val intent = Intent(Intent.ACTION_VIEW, uri).apply { setPackage("com.google.android.apps.maps") }
        if (intent.resolveActivity(context.packageManager) != null) {
            context.startActivity(intent)
        } else {
            val browserUri = Uri.parse("https://www.google.com/maps/dir/?api=1&destination=$lat,$lng")
            context.startActivity(Intent(Intent.ACTION_VIEW, browserUri))
        }
    }

    private fun captureMapView(mapView: View): Bitmap {
        val bitmap = Bitmap.createBitmap(mapView.width, mapView.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        mapView.draw(canvas)
        return bitmap
    }

    private fun saveBitmapToCache(context: Context, bitmap: Bitmap): Uri {
        val dir = File(context.cacheDir, "cache_exports").apply { mkdirs() }
        val file = File(dir, "map_story_${System.currentTimeMillis()}.jpg")
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    private fun shareToInstagramStory(context: Context, bitmap: Bitmap) {
        try {
            val uri = saveBitmapToCache(context, bitmap)
            val intent = Intent("com.instagram.share.ADD_TO_STORY").apply {
                setDataAndType(uri, "image/jpeg")
                setPackage("com.instagram.android")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.grantUriPermission("com.instagram.android", uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, "Instagram tidak terinstall", Toast.LENGTH_SHORT).show()
        } catch (throwable: Exception) {
            Log.e(TAG, "Failed to share map to Instagram Story", throwable)
            Toast.makeText(context, "Gagal membagikan ke Instagram Story.", Toast.LENGTH_SHORT).show()
        }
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
