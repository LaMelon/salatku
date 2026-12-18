package com.example.shalatku.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

open class LocationProvider(private val context: Context? = null) {

    @SuppressLint("MissingPermission")
    open suspend fun getLastLocation(): Pair<Double, Double>? {
        val ctx = context ?: return null
        val hasPermission = ContextCompat.checkSelfPermission(
            ctx,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasPermission) return null

        return try {
            suspendCancellableCoroutine { cont ->
                val client = LocationServices.getFusedLocationProviderClient(ctx)
                client.lastLocation
                    .addOnSuccessListener { loc ->
                        if (cont.isActive) {
                            cont.resume(loc?.let { it.latitude to it.longitude })
                        }
                    }
                    .addOnFailureListener {
                        if (cont.isActive) {
                            cont.resume(null)
                        }
                    }
            }
        } catch (_: SecurityException) {
            null
        }
    }

    companion object {
        // Fallback coordinates when device location is unavailable: Yogyakarta, Indonesia
        const val DEFAULT_LATITUDE = -7.7956
        const val DEFAULT_LONGITUDE = 110.3695
    }
}
