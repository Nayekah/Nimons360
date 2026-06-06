package com.example.nayakaghanasubrata.feature.map.presentation

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.os.Handler
import android.os.Looper
import java.io.File
import java.net.URL
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker

class MemberMarkerOverlay(
    private val mapView: MapView,
    val memberMarker: MemberMarker,
    private val context: Context,
    private val customPinFile: File? = null,
    private val onClick: (MemberMarker) -> Unit
) : Marker(mapView) {

    init {
        position = GeoPoint(memberMarker.latitude, memberMarker.longitude)
        setAnchor(ANCHOR_CENTER, ANCHOR_BOTTOM)
        icon = buildIcon()
        title = memberMarker.fullName
        setOnMarkerClickListener { _, _ ->
            onClick(memberMarker)
            true
        }
    }

    private fun buildIcon(): Drawable = MemberAvatarDrawable(
        name = memberMarker.fullName,
        isCurrentUser = memberMarker.isCurrentUser,
        rotation = memberMarker.rotation,
        context = context,
        customPinFile = customPinFile,
        profileImageUrl = memberMarker.profileImageUrl,
        profileImageVersion = memberMarker.profileImageVersion,
        onAvatarLoaded = { mapView.invalidate() },
    )
}

private class MemberAvatarDrawable(
    name: String,
    private val isCurrentUser: Boolean,
    private val rotation: Float,
    context: Context,
    customPinFile: File? = null,
    profileImageUrl: String? = null,
    profileImageVersion: String? = null,
    onAvatarLoaded: () -> Unit = {},
) : Drawable() {

    private val initial: String = name.firstOrNull()?.uppercaseChar()?.toString() ?: "?"

    private val avatarColor: Int = run {
        val palette = intArrayOf(
            Color.parseColor("#4CAF50"), 
            Color.parseColor("#F44336"), 
            Color.parseColor("#FF9800"), 
            Color.parseColor("#9C27B0"), 
            Color.parseColor("#2196F3"), 
            Color.parseColor("#00BCD4"), 
        )
        if (isCurrentUser) Color.parseColor("#1A65E0")
        else palette[Math.abs(name.hashCode()) % (palette.size - 1) + 1]
    }

    private val circlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = avatarColor
        style = Paint.Style.FILL
    }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.STROKE
        strokeWidth = 3f
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 28f
        typeface = Typeface.DEFAULT_BOLD
        textAlign = Paint.Align.CENTER
    }
    private val arrowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = avatarColor
        style = Paint.Style.FILL
    }
    private val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val pinBitmap: Bitmap? = customPinFile
        ?.takeIf { isCurrentUser && it.exists() }
        ?.let { BitmapFactory.decodeFile(it.absolutePath) }
    private var profileBitmap: Bitmap? = null

    private val SIZE_W = 80
    private val SIZE_H = 100
    private val RADIUS = 36f
    private val CX = SIZE_W / 2f
    private val CY = SIZE_H / 2f + 10 

    init {
        val avatarUrl = profileImageUrl?.trim().orEmpty()
        if (pinBitmap == null && avatarUrl.isNotBlank()) {
            MarkerAvatarBitmapCache.load(avatarUrl, profileImageVersion) { bitmap ->
                profileBitmap = bitmap
                invalidateSelf()
                onAvatarLoaded()
            }
        }
    }

    override fun getIntrinsicWidth() = SIZE_W
    override fun getIntrinsicHeight() = SIZE_H

    override fun draw(canvas: Canvas) {
        val b = bounds
        val cx = b.exactCenterX()
        val cy = b.exactCenterY() + 10f

        canvas.save()
        canvas.rotate(rotation, cx, cy)
        val arrowPath = Path().apply {
            moveTo(cx, cy - RADIUS - 18f)
            lineTo(cx - 10f, cy - RADIUS - 2f)
            lineTo(cx + 10f, cy - RADIUS - 2f)
            close()
        }
        canvas.drawPath(arrowPath, arrowPaint)
        canvas.restore()

        if (pinBitmap != null) {
            val destination = android.graphics.RectF(
                cx - RADIUS,
                cy - RADIUS,
                cx + RADIUS,
                cy + RADIUS,
            )
            canvas.drawCircle(cx, cy, RADIUS + 2f, strokePaint)
            canvas.drawBitmap(pinBitmap, null, destination, null)
        } else if (profileBitmap != null) {
            val destination = RectF(
                cx - RADIUS,
                cy - RADIUS,
                cx + RADIUS,
                cy + RADIUS,
            )
            canvas.drawCircle(cx, cy, RADIUS, circlePaint)
            canvas.drawCircle(cx, cy, RADIUS, strokePaint)
            canvas.save()
            canvas.clipPath(Path().apply { addCircle(cx, cy, RADIUS - 2f, Path.Direction.CW) })
            canvas.drawBitmap(profileBitmap!!, null, destination, bitmapPaint)
            canvas.restore()
        } else {
            canvas.drawCircle(cx, cy, RADIUS, circlePaint)
            canvas.drawCircle(cx, cy, RADIUS, strokePaint)

            val textY = cy - (textPaint.descent() + textPaint.ascent()) / 2f
            canvas.drawText(initial, cx, textY, textPaint)
        }
    }

    override fun setAlpha(alpha: Int) { circlePaint.alpha = alpha }
    override fun setColorFilter(cf: android.graphics.ColorFilter?) { circlePaint.colorFilter = cf }
    @Deprecated("Deprecated in Java") override fun getOpacity() = android.graphics.PixelFormat.TRANSLUCENT
}

private object MarkerAvatarBitmapCache {
    private val cache = ConcurrentHashMap<String, Bitmap>()
    private val inFlight = ConcurrentHashMap.newKeySet<String>()
    private val executor = Executors.newFixedThreadPool(2)
    private val mainHandler = Handler(Looper.getMainLooper())

    fun load(rawUrl: String, version: String?, onLoaded: (Bitmap) -> Unit) {
        val resolvedUrl = rawUrl.toAbsoluteImageUrl()
        if (resolvedUrl.isBlank()) return
        val cacheKey = "$resolvedUrl|${version.orEmpty()}"

        cache[cacheKey]?.let { bitmap ->
            onLoaded(bitmap)
            return
        }

        if (!inFlight.add(cacheKey)) return
        executor.execute {
            val bitmap = runCatching {
                val connection = URL(resolvedUrl.withCacheBust(version)).openConnection().apply {
                    connectTimeout = 5_000
                    readTimeout = 5_000
                }
                connection.getInputStream().use { input ->
                    BitmapFactory.decodeStream(input)
                }
            }.getOrNull()

            if (bitmap != null) {
                cache[cacheKey] = bitmap
            }
            inFlight.remove(cacheKey)
            if (bitmap != null) {
                mainHandler.post { onLoaded(bitmap) }
            }
        }
    }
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

private fun String.withCacheBust(version: String?): String {
    val safeVersion = version?.trim().orEmpty()
    if (safeVersion.isBlank()) return this
    val separator = if (contains("?")) "&" else "?"
    return "$this${separator}v=$safeVersion"
}
