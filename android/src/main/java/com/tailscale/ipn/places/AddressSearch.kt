// Copyright (c) Waymesh contributors
// SPDX-License-Identifier: BSD-3-Clause

package com.tailscale.ipn.places

import android.content.Context
import android.location.Address
import android.location.Geocoder
import android.os.Build
import java.io.IOException
import kotlin.coroutines.resume
import kotlinx.coroutines.*

internal data class PlaceAddress(val label: String, val lat: Double, val lon: Double)

internal sealed interface AddressResult {
  data class Matches(val items: List<PlaceAddress>) : AddressResult

  data object Unavailable : AddressResult
}

internal fun validAddresses(items: List<PlaceAddress>) =
    items
        .filter { it.label.isNotBlank() && it.lat in -90.0..90.0 && it.lon in -180.0..180.0 }
        .distinctBy { it.label.lowercase() }
        .take(5)

private val coordinatePrefix = Regex("""[+\-\d.,\s]+""")

internal suspend fun searchAddresses(
    text: String,
    lookup: suspend (String) -> List<PlaceAddress>,
): AddressResult {
  val query = text.trim()
  if (query.length < 3) return AddressResult.Matches(emptyList())
  val parts = query.split(',')
  if (parts.size == 2) {
    val lat = parts[0].trim().toDoubleOrNull()
    val lon = parts[1].trim().toDoubleOrNull()
    if (lat != null && lon != null) {
      return AddressResult.Matches(validAddresses(listOf(PlaceAddress(query, lat, lon))))
    }
  }
  // Don't leak a partial coordinate pair while someone pauses to type the
  // longitude. Longer digit-only postal codes remain valid search terms.
  if (coordinatePrefix.matches(query) && (query.length <= 3 || !query.all(Char::isDigit))) {
    return AddressResult.Matches(emptyList())
  }
  delay(425)
  return withTimeoutOrNull(6500) {
    try {
      AddressResult.Matches(validAddresses(lookup(query)))
    } catch (_: IOException) {
      AddressResult.Unavailable
    } catch (_: IllegalArgumentException) {
      AddressResult.Unavailable
    } catch (_: SecurityException) {
      AddressResult.Unavailable
    }
  } ?: AddressResult.Unavailable
}

// Older geocoders block and cannot be cancelled while a lookup is in flight.
// Bound their concurrency so typing never creates a backlog of running calls.
private val legacyGeocoding = Dispatchers.IO.limitedParallelism(1)

@Suppress("DEPRECATION")
internal suspend fun geocode(context: Context, query: String): List<PlaceAddress> =
    withContext(if (Build.VERSION.SDK_INT >= 33) Dispatchers.IO else legacyGeocoding) {
      if (!Geocoder.isPresent()) throw IOException()
      val geocoder = Geocoder(context)
      val results: List<Address> =
          if (Build.VERSION.SDK_INT >= 33) {
            suspendCancellableCoroutine { continuation ->
              geocoder.getFromLocationName(
                  query,
                  5,
                  object : Geocoder.GeocodeListener {
                    override fun onGeocode(addresses: MutableList<Address>) {
                      continuation.resume(addresses)
                    }

                    override fun onError(errorMessage: String?) {
                      continuation.resumeWith(Result.failure(IOException()))
                    }
                  },
              )
            }
          } else {
            geocoder.getFromLocationName(query, 5) ?: throw IOException()
          }
      results.mapNotNull { address ->
        if (!address.hasLatitude() || !address.hasLongitude()) return@mapNotNull null
        val label =
            address.getAddressLine(0)
                ?: listOfNotNull(address.featureName, address.locality, address.countryName)
                    .distinct()
                    .joinToString(", ")
        PlaceAddress(label.trim(), address.latitude, address.longitude)
      }
    }
