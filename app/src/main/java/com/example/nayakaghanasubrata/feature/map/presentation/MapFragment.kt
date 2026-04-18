package com.example.nayakaghanasubrata.feature.map.presentation

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Color
import android.location.Geocoder
import android.os.Build
import android.os.Bundle
import android.os.Looper
import android.text.Editable
import android.text.TextWatcher
import android.util.Log
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.animation.AnimationUtils
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.nayakaghanasubrata.R
import com.example.nayakaghanasubrata.databinding.FragmentMapBinding
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.material.chip.Chip
import com.google.android.gms.tasks.CancellationTokenSource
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
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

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
    private var selfMarkerOverlay: MemberMarkerOverlay? = null
    private var searchResultOverlay: Marker? = null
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

    companion object {
        private const val CURRENT_USER_MARKER_ID = -1
        private const val TAG = "MapFragment"
        private const val SEARCH_PREFS_NAME = "map_search_prefs"
        private const val SEARCH_RECENTS_KEY = "recent_queries"
        private const val SEARCH_RECENTS_MAX = 8
        private const val PLACE_SEARCH_CACHE_MAX = 40
        private const val NOMINATIM_SEARCH_URL = "https://nominatim.openstreetmap.org/search"
    }

    private sealed class SearchSuggestion {
        data class Member(val marker: MemberMarker) : SearchSuggestion()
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
        val point: GeoPoint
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
        searchPrefs = requireContext().getSharedPreferences(SEARCH_PREFS_NAME, Context.MODE_PRIVATE)
        recentQueries.clear()
        recentQueries.addAll(loadRecentQueries())

        setupOsmdroid()
        setupMap()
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
        binding.mapView.overlays.clear()
        memberMarkerMap.clear()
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

        binding.searchBar.setOnEditorActionListener { _, actionId, event ->
            val searchTriggered = actionId == EditorInfo.IME_ACTION_SEARCH ||
                (event?.action == KeyEvent.ACTION_DOWN && event.keyCode == KeyEvent.KEYCODE_ENTER)
            if (!searchTriggered) return@setOnEditorActionListener false

            performMapSearch(binding.searchBar.text?.toString().orEmpty(), fromSuggestion = null)
            true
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

        updateCurrentUserMarker(state, mapView)
        mapView.invalidate()
    }

    private fun shouldShowMarker(marker: MemberMarker, state: MapUiState): Boolean {
        if (state.selectedFamilyId == 0) return true
        return state.memberFamilyIds[marker.userId]?.contains(state.selectedFamilyId) == true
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
            isCurrentUser = true
        )

        selfMarkerOverlay?.let { mapView.overlays.remove(it) }
        val overlay = runCatching {
            MemberMarkerOverlay(
                mapView = mapView,
                memberMarker = selfMarker,
                context = requireContext(),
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
        with(binding) {
            tvUserName.text = marker.fullName
            tvUserEmail.text = marker.email
            tvUserAvatarInitial.text = marker.fullName.firstOrNull()?.uppercaseChar()?.toString() ?: "?"
            tvBatteryLevel.text = "${marker.batteryLevel}%"
            tvLocationCoords.text = "%.3f, %.3f".format(marker.latitude, marker.longitude)
            tvNetworkType.text = if (marker.internetStatus == "wifi") "Wi-Fi" else "Mobile"
            ivNetworkIcon.setImageResource(
                if (marker.internetStatus == "wifi") R.drawable.ic_wifi else R.drawable.ic_mobile_data
            )

            if (userInfoCard.visibility != View.VISIBLE) {
                userInfoCard.visibility = View.VISIBLE
                userInfoCard.startAnimation(AnimationUtils.loadAnimation(requireContext(), R.anim.slide_up))
            }
        }
    }

    private fun hideUserInfoCard() {
        val binding = _binding ?: return
        if (binding.userInfoCard.visibility != View.VISIBLE) return

        val anim = AnimationUtils.loadAnimation(requireContext(), R.anim.slide_down)
        binding.userInfoCard.startAnimation(anim)
        binding.userInfoCard.visibility = View.GONE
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
        binding.mapView.controller.setZoom(17.0)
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

            val recentSuggestions = recentQueries
                .asSequence()
                .filter { it.contains(query, ignoreCase = true) }
                .sortedByDescending { it.startsWith(query, ignoreCase = true) }
                .map { SearchSuggestion.Recent(it) }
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
                geocodeCandidates(query, maxResults = 4)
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

            updateSearchSuggestions(
                (recentSuggestions + memberSuggestions + placeSuggestions)
                    .distinctBy { suggestionLabel(it) }
                    .take(8)
            )
        }
    }

    private fun buildDefaultSuggestions(state: MapUiState): List<SearchSuggestion> {
        val recentSuggestions = recentQueries.map { SearchSuggestion.Recent(it) }
        val memberSuggestions = buildSearchableMembers(state, onlyVisible = true)
            .take(5)
            .map { SearchSuggestion.Member(it) }

        return (recentSuggestions + memberSuggestions)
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
                    isCurrentUser = true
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

    private fun focusMarker(marker: MemberMarker) {
        clearSearchResultOverlay()
        viewModel.onMarkerTapped(marker)
        binding.mapView.controller.setZoom(18.0)
        binding.mapView.controller.animateTo(GeoPoint(marker.latitude, marker.longitude))
    }

    private fun clearSearchResultOverlay() {
        searchResultOverlay?.let { binding.mapView.overlays.remove(it) }
        searchResultOverlay = null
        binding.mapView.invalidate()
    }

    private fun focusLocation(title: String, subtitle: String, point: GeoPoint) {
        if (!binding.mapView.isAttachedToWindow) return

        viewModel.onDismissMarkerInfo()
        hideUserInfoCard()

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
        val geocoderResults = mutableListOf<PlaceCandidate>()
        for (variant in variants) {
            geocoderResults += geocoderCandidates(variant, limit)
            if (geocoderResults.size >= limit) break
        }

        val remaining = (limit - geocoderResults.size).coerceAtLeast(0)
        val nominatimResults = mutableListOf<PlaceCandidate>()
        if (remaining > 0) {
            for (variant in variants) {
                nominatimResults += nominatimCandidates(variant, remaining)
                if (nominatimResults.size >= remaining) break
            }
        }

        val merged = (geocoderResults + nominatimResults)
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
            "ui" -> variants.add("Universitas Indonesia")
            "its" -> variants.add("Institut Teknologi Sepuluh Nopember")
        }
        return variants
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase(Locale.ROOT) }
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