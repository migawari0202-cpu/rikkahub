package me.rerere.rikkahub.data.ai.tools.local

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Looper
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import me.rerere.ai.core.Tool
import me.rerere.ai.ui.UIMessagePart
import java.time.Instant
import java.util.Locale
import kotlin.coroutines.resume

private const val MAX_LAST_KNOWN_AGE_MS = 3 * 60 * 1000L
private const val FIX_TIMEOUT_MS = 8_000L
private const val TOOL_TIMEOUT_MS = 20_000L

/**
 * 現在地を取得するツール。
 *
 * 取得そのものにはユーザー確認を挟まない（必要なときだけ取りに行く）。
 * 権限が無いときだけエラーを返し、アシスタント設定のローカルツール画面で権限を求める運用に任せる。
 */
internal fun buildLocationTool(context: Context): Tool = Tool(
    name = "get_current_location",
    description = """
        Get the user's current device location: latitude/longitude, accuracy in meters, and a
        reverse-geocoded address when the device can resolve one.
        Use it whenever the answer depends on where the user is now (weather, nearby places, local
        time, etc.) instead of guessing.
        Requires the location permission; if it is not granted, an error is returned asking the
        user to enable it in the assistant's local tools settings.
    """.trimIndent().replace("\n", " "),
    parameters = { null },
    execute = { _ ->
        if (!hasLocationPermission(context)) {
            val payload = buildJsonObject {
                put("error", "NO_PERMISSION")
                put(
                    "message",
                    "Location permission is not granted. Please ask the user to enable the " +
                        "location permission in the assistant's local tools settings."
                )
            }
            return@Tool listOf(UIMessagePart.Text(payload.toString()))
        }

        val location = withTimeoutOrNull(TOOL_TIMEOUT_MS) { getCurrentLocation(context) }
        if (location == null) {
            val payload = buildJsonObject {
                put("error", "UNAVAILABLE")
                put(
                    "message",
                    "Could not get a location fix. Location services may be off or out of range."
                )
            }
            return@Tool listOf(UIMessagePart.Text(payload.toString()))
        }

        val address = reverseGeocode(context, location.latitude, location.longitude)
        val payload = buildJsonObject {
            put("latitude", location.latitude)
            put("longitude", location.longitude)
            put("accuracy_meters", location.accuracy.toDouble())
            if (location.hasAltitude()) put("altitude_meters", location.altitude)
            put("timestamp", Instant.ofEpochMilli(location.time).toString())
            if (address != null) {
                put(
                    "address",
                    buildJsonObject {
                        put("full", address.getAddressLine(0) ?: "")
                        put("locality", address.locality ?: "")
                        put("admin_area", address.adminArea ?: "")
                        put("country", address.countryName ?: "")
                        put("country_code", address.countryCode ?: "")
                    }
                )
            }
        }
        listOf(UIMessagePart.Text(payload.toString()))
    }
)

private fun hasLocationPermission(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED

private suspend fun getCurrentLocation(context: Context): Location? = withContext(Dispatchers.IO) {
    val manager = context.getSystemService(LocationManager::class.java)
        ?: return@withContext null
    val providers = enabledProviders(manager)
    if (providers.isEmpty()) return@withContext null

    // 新しめの last known location があればそれを使う（速くて電力を食わない）
    val lastKnown = providers.asSequence()
        .mapNotNull { provider -> runCatching { manager.getLastKnownLocation(provider) }.getOrNull() }
        .maxByOrNull { it.time }
    if (lastKnown != null && System.currentTimeMillis() - lastKnown.time < MAX_LAST_KNOWN_AGE_MS) {
        return@withContext lastKnown
    }

    // 無い/古いときは新しい測位を待つ。どれも取れなければ最後の既知値で妥協する
    for (provider in providers) {
        val fresh = withTimeoutOrNull(FIX_TIMEOUT_MS) { requestLocationUpdate(manager, provider) }
        if (fresh != null) return@withContext fresh
    }
    lastKnown
}

private fun enabledProviders(manager: LocationManager): List<String> = buildList {
    val candidates = buildList {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) add(LocationManager.FUSED_PROVIDER)
        add(LocationManager.NETWORK_PROVIDER)
        add(LocationManager.GPS_PROVIDER)
    }
    candidates.forEach { provider ->
        runCatching { if (manager.isProviderEnabled(provider)) add(provider) }
    }
}

@Suppress("MissingPermission")
private suspend fun requestLocationUpdate(
    manager: LocationManager,
    provider: String,
): Location? = suspendCancellableCoroutine { continuation ->
    val listener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            runCatching { manager.removeUpdates(this) }
            runCatching { continuation.resume(location) }
        }
    }
    continuation.invokeOnCancellation {
        runCatching { manager.removeUpdates(listener) }
    }
    val registered = runCatching {
        manager.requestLocationUpdates(provider, 0L, 0f, listener, Looper.getMainLooper())
    }
    if (registered.isFailure) {
        runCatching { manager.removeUpdates(listener) }
        runCatching { continuation.resume(null) }
    }
}

private suspend fun reverseGeocode(context: Context, latitude: Double, longitude: Double): Address? =
    withContext(Dispatchers.IO) {
        if (!Geocoder.isPresent()) return@withContext null
        runCatching {
            @Suppress("DEPRECATION")
            Geocoder(context, Locale.getDefault()).getFromLocation(latitude, longitude, 1)
        }.getOrNull()?.firstOrNull()
    }
