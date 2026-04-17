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
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.nayakaghanasubrata.R
import com.example.nayakaghanasubrata.core.session.SessionManager
import com.example.nayakaghanasubrata.databinding.FragmentMapBinding
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.material.chip.Chip
import kotlinx.coroutines.launch
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.mylocation.GpsMyLocationProvider
import org.osmdroid.views.overlay.mylocation.MyLocationNewOverlay
import org.osmdroid.views.MapView
import android.graphics.drawable.Drawable

class MapFragment : Fragment() {

    private var _binding: FragmentMapBinding? = null
    private val binding get() = _binding!!

    private val viewModel: MapViewModel by viewModels()
    private lateinit var fusedLocationClient: FusedLocationProviderClient
    private lateinit var sessionManager: SessionManager
    private var hasCentered = false

    private val markerMap = mutableMapOf<Int, MemberMarkerOverlay>()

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
        sessionManager = SessionManager(requireContext())
        viewModel.initSession(sessionManager)

        setupOsmdroid()
        setupMap()
        setupClickListeners()
        checkLocationPermission()
        observeUiState()
    }

    override fun onStart() {
        super.onStart()
        viewModel.registerOrientationSensor()
    }

    override fun onResume() {
        super.onResume()
        binding.mapView.onResume()
        val userName = viewModel.currentUserName
        viewModel.startSendingPresence(userName)
    }

    override fun onPause() {
        super.onPause()
        binding.mapView.onPause()
        viewModel.unregisterOrientationSensor()
        viewModel.stopSendingPresence()
    }

    override fun onDestroyView() {
        binding.mapView.overlays.clear()
        markerMap.clear()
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
            fusedLocationClient.requestLocationUpdates(
                request,
                object : LocationCallback() {
                    override fun onLocationResult(result: LocationResult) {
                        result.lastLocation?.let { loc ->
                            viewModel.onLocationUpdated(loc.latitude, loc.longitude)
                        }
                    }
                },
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
        if (group.childCount == state.familyChips.size) return

        group.removeAllViews()
        state.familyChips.forEach { chip ->
            val chipView = Chip(requireContext()).apply {
                text = chip.name
                isCheckable = true
                isChecked = chip.id == state.selectedFamilyId
                setChipBackgroundColorResource(
                    if (isChecked) R.color.chip_selected_bg else R.color.chip_default_bg
                )
                setTextColor(
                    if (isChecked) Color.WHITE
                    else ContextCompat.getColor(requireContext(), R.color.text_primary)
                )
                chipCornerRadius = 50f
                setOnCheckedChangeListener { _, checked ->
                    if (checked) viewModel.onFamilyChipSelected(chip.id)
                }
            }
            group.addView(chipView)
        }
    }

    private fun updateMarkers(state: MapUiState) {
        val binding = _binding ?: return
        val mapView = _binding?.mapView ?: return

        if (!isAdded || view == null) return
        if (!binding.mapView.isAttachedToWindow) return

        val overlays = mapView.overlays

        val toRemove = markerMap.keys - state.memberMarkers.keys
        toRemove.forEach { uid ->
            markerMap[uid]?.let { overlays.remove(it) }
            markerMap.remove(uid)
        }

        state.memberMarkers.values
            .filter { shouldShowMarker(it, state) }
            .forEach { member ->
                val existing = markerMap[member.userId]
                if (existing != null) {
                    existing.position = GeoPoint(member.latitude, member.longitude)
                    existing.icon = buildAvatarDrawable(member)
                } else {
                    val overlay = MemberMarkerOverlay(
                        mapView = mapView,
                        memberMarker = member,
                        context = requireContext(),
                        onClick = { viewModel.onMarkerTapped(it) }
                    )
                    overlays.add(overlay)
                    markerMap[member.userId] = overlay
                }
            }

        updateCurrentUserMarker(state, mapView)
        mapView.invalidate()
    }

    private fun shouldShowMarker(marker: MemberMarker, state: MapUiState): Boolean {
        if (state.selectedFamilyId == 0) return true
        // Family-based filtering would need family membership data per userId.
        // For now show all when "All Families" or match by family id if extended.
        return true
    }

    private fun updateCurrentUserMarker(state: MapUiState, mapView: MapView) {
        if (!isAdded || view == null) return
        if (!binding.mapView.isAttachedToWindow) return

        val ME_ID = -1
        val overlays = mapView.overlays

        val selfMarker = MemberMarker(
            userId = ME_ID,
            fullName = viewModel.currentUserName ?: "Me",
            email = viewModel.currentUserEmail ?: "",
            latitude = state.currentLat,
            longitude = state.currentLng,
            rotation = state.currentRotation,
            batteryLevel = state.batteryLevel,
            isCharging = state.isCharging,
            internetStatus = state.internetStatus,
            isCurrentUser = true
        )

        val existing = markerMap[ME_ID]
        if (existing != null) {
            existing.position = GeoPoint(state.currentLat, state.currentLng)
            existing.icon = buildAvatarDrawable(selfMarker)
        } else {
            val overlay = MemberMarkerOverlay(
                mapView = mapView,
                memberMarker = selfMarker,
                context = requireContext(),
                onClick = { viewModel.onMarkerTapped(it) }
            )
            overlays.add(overlay)
            markerMap[ME_ID] = overlay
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

    private fun buildAvatarDrawable(member: MemberMarker): Drawable {
        return ContextCompat.getDrawable(
            requireContext(),
            org.osmdroid.library.R.drawable.marker_default
        )!!
    }
    


}