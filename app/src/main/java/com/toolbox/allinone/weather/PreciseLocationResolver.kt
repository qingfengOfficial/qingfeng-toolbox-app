package com.toolbox.allinone.weather

import android.Manifest
import android.annotation.SuppressLint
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
import java.util.Locale
import kotlin.coroutines.resume

/**
 * 使用 Android 系统定位 + Geocoder，把天气定位提升到县/乡镇级附近坐标。
 * 关键修复：不再只依赖 getLastKnownLocation；没有缓存位置时主动请求一次定位，多个定位源并发请求，最多等待约 10 秒。
 */
object PreciseLocationResolver {
    suspend fun resolve(context: Context): CityInfo? = withContext(Dispatchers.IO) {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!fine && !coarse) return@withContext null

        val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return@withContext null
        // Android 12+ 可只授予大致位置；这种情况下优先 NETWORK，避免 GPS provider 被拒绝。
        val providerOrder = if (fine) {
            listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
        } else {
            listOf(LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER)
        }
        val providers = providerOrder.filter { provider ->
            runCatching { manager.isProviderEnabled(provider) }.getOrDefault(false)
        }
        if (providers.isEmpty()) return@withContext null

        val lastKnown = providers.mapNotNull { provider ->
            runCatching { manager.getLastKnownLocation(provider) }.getOrNull()
        }.filter { it.time > 0L }
            .maxByOrNull { it.time }

        // 最近 10 分钟的位置直接用于首屏；否则并发请求可用 provider，最多等待 10 秒，
        // 避免旧实现先等 GPS 8 秒、再等 NETWORK 8 秒导致首次进入迟迟没有天气。
        val freshEnough = lastKnown?.takeIf { System.currentTimeMillis() - it.time < 10 * 60 * 1000L }
        val location = freshEnough
            ?: requestBestUpdate(manager, providers)
            ?: lastKnown
            ?: return@withContext null

        val addresses = reverseGeocode(context, location.latitude, location.longitude)
        val address = addresses.firstOrNull()
        val province = address?.adminArea.orEmpty().ifBlank { "定位地区" }
        val city = address?.locality.orEmpty()
            .ifBlank { address?.subAdminArea.orEmpty() }
            .ifBlank { province }
        val district = address?.subLocality.orEmpty().ifBlank { address?.subAdminArea.orEmpty() }
        val town = address?.subLocality.orEmpty().ifBlank { address?.premises.orEmpty() }.ifBlank { address?.thoroughfare.orEmpty() }
        CityInfo(
            name = city,
            province = province,
            adcode = "location-${location.latitude}-${location.longitude}",
            lat = location.latitude,
            lon = location.longitude,
            district = district,
            town = town,
            isLocation = true
        )
    }

    @SuppressLint("MissingPermission")
    private suspend fun requestBestUpdate(manager: LocationManager, providers: List<String>): Location? =
        withTimeoutOrNull(10_000L) {
            suspendCancellableCoroutine { continuation ->
                val lock = Any()
                var completed = false
                val listener = object : LocationListener {
                    override fun onLocationChanged(location: Location) {
                        val shouldComplete = synchronized(lock) {
                            if (completed) false else {
                                completed = true
                                true
                            }
                        }
                        if (shouldComplete) {
                            runCatching { manager.removeUpdates(this) }
                            if (continuation.isActive) continuation.resume(location)
                        }
                    }
                    override fun onProviderEnabled(provider: String) = Unit
                    override fun onProviderDisabled(provider: String) = Unit
                    @Deprecated("Deprecated in Android SDK")
                    override fun onStatusChanged(provider: String?, status: Int, extras: android.os.Bundle?) = Unit
                }

                val registeredCount = synchronized(lock) {
                    providers.count { provider ->
                        runCatching {
                            manager.requestLocationUpdates(provider, 0L, 0f, listener, Looper.getMainLooper())
                            true
                        }.getOrDefault(false)
                    }
                }
                if (registeredCount == 0) {
                    val shouldComplete = synchronized(lock) {
                        if (completed) false else {
                            completed = true
                            true
                        }
                    }
                    if (shouldComplete && continuation.isActive) continuation.resume(null)
                }
                continuation.invokeOnCancellation {
                    runCatching { manager.removeUpdates(listener) }
                }
            }
        }

    suspend fun resolveName(context: Context, query: String): List<CityInfo> = withContext(Dispatchers.IO) {
        val q = query.trim()
        if (q.isBlank() || !Geocoder.isPresent()) return@withContext emptyList()
        runCatching {
            @Suppress("DEPRECATION")
            Geocoder(context, Locale.CHINA).getFromLocationName(q, 8).orEmpty().mapIndexed { index, address ->
                val province = address.adminArea.orEmpty().ifBlank { "中国" }
                val city = address.locality.orEmpty().ifBlank { address.subAdminArea.orEmpty() }.ifBlank { address.featureName.orEmpty() }.ifBlank { q }
                val district = address.subLocality.orEmpty().ifBlank { address.subAdminArea.orEmpty() }
                val town = address.subLocality.orEmpty().ifBlank { address.premises.orEmpty() }.ifBlank { address.thoroughfare.orEmpty() }
                CityInfo(
                    name = city,
                    province = province,
                    adcode = "geo-${address.latitude}-${address.longitude}-$index",
                    lat = address.latitude,
                    lon = address.longitude,
                    district = district,
                    town = town,
                    isLocation = false
                )
            }
        }.getOrDefault(emptyList())
    }

    private suspend fun reverseGeocode(context: Context, lat: Double, lon: Double): List<Address> {
        if (!Geocoder.isPresent()) return emptyList()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return suspendCancellableCoroutine { continuation ->
                val geocoder = Geocoder(context, Locale.CHINA)
                geocoder.getFromLocation(lat, lon, 3, object : Geocoder.GeocodeListener {
                    override fun onGeocode(addresses: MutableList<Address>) {
                        if (continuation.isActive) continuation.resume(addresses)
                    }
                    override fun onError(errorMessage: String?) {
                        if (continuation.isActive) continuation.resume(emptyList())
                    }
                })
            }
        }
        @Suppress("DEPRECATION")
        return runCatching { Geocoder(context, Locale.CHINA).getFromLocation(lat, lon, 3).orEmpty() }.getOrDefault(emptyList())
    }
}
