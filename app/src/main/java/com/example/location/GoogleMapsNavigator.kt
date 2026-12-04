package com.example.location

import android.content.Context
import android.content.Intent
import android.net.Uri
import java.util.Locale

/**
 * Opens real GPS coordinates in Google Maps app when available, with automatic fallback to
 * supported Google Maps web navigation/search URLs. Never fabricates distance or ETA values.
 */
object GoogleMapsNavigator {

    fun buildGeoPinUri(latitude: Double, longitude: Double, label: String): Uri {
        val safeLabel = Uri.encode(label.ifBlank { "C&A GAS Location" })
        val latStr = String.format(Locale.US, "%.6f", latitude)
        val lngStr = String.format(Locale.US, "%.6f", longitude)
        return Uri.parse("geo:$latStr,$lngStr?q=$latStr,$lngStr($safeLabel)")
    }

    fun buildWebPinUri(latitude: Double, longitude: Double): Uri {
        val latStr = String.format(Locale.US, "%.6f", latitude)
        val lngStr = String.format(Locale.US, "%.6f", longitude)
        return Uri.parse("https://www.google.com/maps/search/?api=1&query=$latStr,$lngStr")
    }

    fun buildNavigationAppUri(latitude: Double, longitude: Double): Uri {
        val latStr = String.format(Locale.US, "%.6f", latitude)
        val lngStr = String.format(Locale.US, "%.6f", longitude)
        return Uri.parse("google.navigation:q=$latStr,$lngStr")
    }

    fun buildWebDirectionsUri(latitude: Double, longitude: Double): Uri {
        val latStr = String.format(Locale.US, "%.6f", latitude)
        val lngStr = String.format(Locale.US, "%.6f", longitude)
        return Uri.parse("https://www.google.com/maps/dir/?api=1&destination=$latStr,$lngStr")
    }

    fun openLocationInGoogleMaps(
        context: Context,
        latitude: Double,
        longitude: Double,
        label: String
    ): Boolean {
        val appIntent = Intent(Intent.ACTION_VIEW, buildGeoPinUri(latitude, longitude, label)).apply {
            setPackage("com.google.android.apps.maps")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            if (appIntent.resolveActivity(context.packageManager) != null) {
                context.startActivity(appIntent)
                true
            } else {
                val webIntent = Intent(Intent.ACTION_VIEW, buildWebPinUri(latitude, longitude)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(webIntent)
                true
            }
        }.getOrElse {
            runCatching {
                val webIntent = Intent(Intent.ACTION_VIEW, buildWebPinUri(latitude, longitude)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(webIntent)
                true
            }.getOrDefault(false)
        }
    }

    fun openDirectionsInGoogleMaps(
        context: Context,
        latitude: Double,
        longitude: Double
    ): Boolean {
        val navIntent = Intent(Intent.ACTION_VIEW, buildNavigationAppUri(latitude, longitude)).apply {
            setPackage("com.google.android.apps.maps")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            if (navIntent.resolveActivity(context.packageManager) != null) {
                context.startActivity(navIntent)
                true
            } else {
                val webIntent = Intent(Intent.ACTION_VIEW, buildWebDirectionsUri(latitude, longitude)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(webIntent)
                true
            }
        }.getOrElse {
            runCatching {
                val webIntent = Intent(Intent.ACTION_VIEW, buildWebDirectionsUri(latitude, longitude)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(webIntent)
                true
            }.getOrDefault(false)
        }
    }
}
