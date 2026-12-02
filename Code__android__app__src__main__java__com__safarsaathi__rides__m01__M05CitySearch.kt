package com.safarsaathi.rides.m01

import android.content.Context
import android.content.pm.PackageManager
import com.google.android.libraries.places.api.Places
import com.google.android.libraries.places.api.model.AutocompleteSessionToken
import com.google.android.libraries.places.api.model.Place
import com.google.android.libraries.places.api.model.PlaceTypes
import com.google.android.libraries.places.api.net.FetchPlaceRequest
import com.google.android.libraries.places.api.net.FindAutocompletePredictionsRequest
import com.google.android.libraries.places.api.net.PlacesClient
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.Locale
import kotlin.coroutines.resume

data class CitySuggestion(val placeId: String, val name: String, val detail: String)
data class SelectedCity(val name: String, val point: RidePoint)

/** Google Places predictions; service availability is checked separately against M03. */
internal class M05CitySearch(context: Context) {
    private val client: PlacesClient by lazy {
        val app = context.applicationContext
        val metadata = app.packageManager.getApplicationInfo(app.packageName,
            PackageManager.GET_META_DATA).metaData
        val key = metadata?.getString("com.google.android.geo.API_KEY").orEmpty()
        check(key.isNotBlank()) { "City search needs a Maps API key." }
        if (!Places.isInitialized()) Places.initializeWithNewPlacesApiEnabled(app, key)
        Places.createClient(app)
    }

    suspend fun predict(query: String, session: AutocompleteSessionToken,
                        citiesOnly: Boolean = true): Result<List<CitySuggestion>> =
        suspendCancellableCoroutine { continuation ->
            try {
                val cancellation = CancellationTokenSource()
                continuation.invokeOnCancellation { cancellation.cancel() }
                val builder = FindAutocompletePredictionsRequest.builder()
                    .setQuery(query)
                    .setCountries(listOf("IN"))
                    .setSessionToken(session)
                    .setCancellationToken(cancellation.token)
                if (citiesOnly) builder.setTypesFilter(listOf(PlaceTypes.CITIES))
                val request = builder.build()
                client.findAutocompletePredictions(request)
                    .addOnSuccessListener { response ->
                        if (continuation.isActive) continuation.resume(Result.success(
                            response.autocompletePredictions.map { prediction ->
                                CitySuggestion(prediction.placeId,
                                    prediction.getPrimaryText(null).toString(),
                                    prediction.getSecondaryText(null).toString())
                            }.distinctBy { city ->
                                city.name.lowercase(Locale.ROOT) to city.detail
                                    .replace(Regex("\\b[0-9]{6}\\b"), "")
                                    .replace(Regex("\\s+,"), ",")
                                    .replace(Regex("\\s+"), " ").trim().lowercase(Locale.ROOT)
                            }))
                    }.addOnFailureListener { error ->
                        if (continuation.isActive) continuation.resume(Result.failure(error))
                    }
            } catch (error: Exception) {
                if (continuation.isActive) continuation.resume(Result.failure(error))
            }
        }

    suspend fun resolve(city: CitySuggestion, session: AutocompleteSessionToken): Result<SelectedCity> =
        suspendCancellableCoroutine { continuation ->
            try {
                val cancellation = CancellationTokenSource()
                continuation.invokeOnCancellation { cancellation.cancel() }
                val request = FetchPlaceRequest.builder(city.placeId, listOf(Place.Field.LOCATION))
                    .setSessionToken(session)
                    .setCancellationToken(cancellation.token)
                    .build()
                client.fetchPlace(request)
                    .addOnSuccessListener { response ->
                        val location = response.place.location
                        if (continuation.isActive) continuation.resume(if (location == null)
                            Result.failure(IllegalStateException("City location is unavailable."))
                        else Result.success(SelectedCity(city.name, RidePoint(location.latitude, location.longitude))))
                    }.addOnFailureListener { error ->
                        if (continuation.isActive) continuation.resume(Result.failure(error))
                    }
            } catch (error: Exception) {
                if (continuation.isActive) continuation.resume(Result.failure(error))
            }
        }
}
