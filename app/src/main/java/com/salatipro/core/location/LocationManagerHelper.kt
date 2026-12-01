package com.salatipro.core.location

import android.annotation.SuppressLint
import android.content.Context
import android.location.Geocoder
import android.location.Location
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.salatipro.domain.model.CityInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.time.ZoneId
import java.util.Locale
import kotlin.coroutines.resume

class LocationManagerHelper(private val context: Context) {

    @SuppressLint("MissingPermission")
    suspend fun getCurrentCity(): Result<CityInfo> = withContext(Dispatchers.IO) {
        runCatching {
            val client = LocationServices.getFusedLocationProviderClient(context)
            val loc: Location = suspendCancellableCoroutine<Location?> { cont ->
                client.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, null)
                    .addOnSuccessListener { location ->
                        if (location != null) {
                            cont.resume(location)
                        } else {
                            client.lastLocation
                                .addOnSuccessListener { last -> cont.resume(last) }
                                .addOnFailureListener { cont.resume(null) }
                        }
                    }
                    .addOnFailureListener { cont.resume(null) }
            } ?: error("تعذر تحديد الموقع الحالي. تأكد من تفعيل خدمة الموقع (GPS).")

            @Suppress("DEPRECATION")
            val address = runCatching {
                Geocoder(context, Locale("ar")).getFromLocation(loc.latitude, loc.longitude, 1)?.firstOrNull()
            }.getOrNull()

            val cityAr = address?.locality ?: address?.adminArea ?: "موقعك الحالي"
            val countryAr = address?.countryName ?: ""
            CityInfo(
                id = "gps_current",
                arabicName = cityAr,
                englishName = cityAr,
                countryArabic = countryAr,
                countryEnglish = countryAr,
                latitude = loc.latitude,
                longitude = loc.longitude,
                timeZoneId = ZoneId.systemDefault().id
            )
        }
    }
}
