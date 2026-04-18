package com.example.nayakaghanasubrata.feature.map.presentation

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Bundle
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.animation.AnimationUtils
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
import kotlinx.coroutines.launch
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView

class MapFragment : Fragment() {

    private var _binding: FragmentMapBinding? = null
    private val binding get() = _binding!!

    private val viewModel: MapViewModel by viewModels()
    private lateinit var fusedLocationClient: FusedLocationProviderClient
    private var locationCallback: LocationCallback? = null
    private var hasCenteredOnUser = false

    private val memberMarkerMap = mutableMapOf<Int, MemberMarkerOverlay>()
    private var selfMarkerOverlay: MemberMarkerOverlay? = null

    companion object {
        private const val CURRENT_USER_MARKER_ID = -1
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

        setupOsmdroid()
        setupMap()
        setupClickListeners()
        checkLocationPermission()
        observeUiState()
    }

    override fun onResume() {
        super.onResume()
        binding.mapView.onResume()
        hasCenteredOnUser = false
        recenterToCurrentLocation(viewModel.uiState.value)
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
        binding.mapView.overlays.clear()
        memberMarkerMap.clear()
        selfMarkerOverlay = null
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

    private fun setupClickListeners() {
        binding.btnCloseUserInfo.setOnClickListener {
            hideUserInfoCard()
            viewModel.onDismissMarkerInfo()
        }
    }

    private fun checkLocationPermission() {
        val fine = ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.ACCESS_FINE_LOCATION)
        val coarse = ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.ACCESS_COARSE_LOCATION)
        if (fine == PackageManager.PERMISSION_GRANTED || coarse == PackageManager.PERMISSION_GRANTED) {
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

    private fun startLocationUpdates() {
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(requireActivity())
        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 1000L)
            .setMinUpdateIntervalMillis(500L)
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

        if (!isAdded || view == null) return

        val overlays = mapView.overlays

        val toRemove = memberMarkerMap.keys - state.memberMarkers.keys
        toRemove.forEach { uid ->
            memberMarkerMap[uid]?.let { overlays.remove(it) }
            memberMarkerMap.remove(uid)
        }

        state.memberMarkers.values
            .filter { shouldShowMarker(it, state) }
            .forEach { member ->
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
        if (!isAdded || view == null) return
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
        val overlay = MemberMarkerOverlay(
            mapView = mapView,
            memberMarker = selfMarker,
            context = requireContext(),
            onClick = { viewModel.onMarkerTapped(it) }
        )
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

        val overlay = MemberMarkerOverlay(
            mapView = mapView,
            memberMarker = marker,
            context = requireContext(),
            onClick = { viewModel.onMarkerTapped(it) }
        )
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