package io.github.seijikohara.femto.data.geocoding

import android.location.Geocoder

/*
 * Android 10-12 stand-ins for the Geocoder listener overloads, which exist only from API 33. Below it the blocking
 * overloads are the only ones there are; callers already run on an IO dispatcher. The results are wrapped in the
 * same GeocodeAnswer the API 33 path produces, so the callers' handling stays shared. Fork addition.
 */

/** Blocking forward lookup for API 29-32. */
internal fun Geocoder.locationNameAnswer(
    text: String,
    maxResults: Int,
): GeocodeAnswer =
    @Suppress("DEPRECATION")
    GeocodeAnswer.Addresses(getFromLocationName(text, maxResults).orEmpty())

/** Blocking reverse lookup for API 29-32. */
internal fun Geocoder.locationAnswer(
    latitude: Double,
    longitude: Double,
    maxResults: Int,
): GeocodeAnswer =
    @Suppress("DEPRECATION")
    GeocodeAnswer.Addresses(getFromLocation(latitude, longitude, maxResults).orEmpty())

