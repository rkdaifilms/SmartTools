package com.smarttools.calendar

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.GeomagneticField
import android.view.WindowManager
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.*
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.Locale
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import org.json.JSONArray
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.abs

private val WorldInk = Color(0xFF10172A)
private val WorldPanel = Color(0xFF1B2740)
private val WorldGold = Color(0xFFFFB84D)
private val WorldMuted = Color(0xFF9EABC2)

private val worldTimeZones: List<String> by lazy {
    ZoneId.getAvailableZoneIds().sorted()
}

@Composable
fun WorldClockCard(language: String = Locale.getDefault().language, selectedCountryCode: String = "NP") {
    var tick by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var search by remember { mutableStateOf("") }
    var expanded by remember { mutableStateOf(false) }
    var visibleCount by remember { mutableIntStateOf(12) }
    val context = LocalContext.current
    var cities by remember { mutableStateOf(emptyList<OfflineCity>()) }
    val displayLocale = remember(language) { Locale.forLanguageTag(language) }
    val datePattern = remember(displayLocale) { DateTimeFormatter.ofPattern("EEE, dd MMM", displayLocale) }
    val timePattern = remember(displayLocale) { DateTimeFormatter.ofPattern("HH:mm:ss", displayLocale) }

    LaunchedEffect(context, selectedCountryCode) {
        cities = withContext(Dispatchers.IO) { OfflineCityDatabase.load(context, selectedCountryCode) }
    }
    LaunchedEffect(Unit) {
        while (true) {
            tick = System.currentTimeMillis()
            delay(1000)
        }
    }
    LaunchedEffect(search) { visibleCount = 12 }

    val matchingCities = remember(cities, search, language, expanded, selectedCountryCode) {
        val term = search.trim()
        val countryCities = cities.filter { it.countryCode.equals(selectedCountryCode, ignoreCase = true) }
        if (term.isBlank()) {
            if (expanded) countryCities.take(40) else countryCities.take(12)
        } else {
            countryCities.asSequence().filter { city ->
                city.name.contains(term, true) ||
                    city.asciiName.contains(term, true) ||
                    city.countryCode.contains(term, true) ||
                    city.countryName(language).contains(term, true) ||
                    city.timeZoneId.contains(term, true)
            }.sortedWith(compareBy<OfflineCity>(
                { if (it.name.equals(term, true) || it.asciiName.equals(term, true)) 0 else 1 },
                { if (it.name.startsWith(term, true) || it.asciiName.startsWith(term, true)) 0 else 1 },
                { it.name }
            )).take(250).toList()
        }
    }
    val shownCities = matchingCities.take(visibleCount)

    Card(colors = CardDefaults.cardColors(containerColor = WorldPanel), shape = RoundedCornerShape(22.dp)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(appText("world", language), color = WorldGold, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.2.sp)
                Text(appText("world_sub", language), color = WorldMuted, fontSize = 12.sp)
            }
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text(when (language) { "hi" -> "शहर या देश खोजें"; "ne" -> "सहर वा देश खोज्नुहोस्"; "bn" -> "শহর বা দেশ খুঁজুন"; "ur" -> "شہر یا ملک تلاش کریں"; else -> "Search city or country" }) },
                placeholder = { Text(when (language) { "hi" -> "जैसे Kathmandu, Tokyo, Nepal"; "ne" -> "जस्तै Kathmandu, Tokyo, Nepal"; "bn" -> "যেমন Kathmandu, Tokyo, Nepal"; "ur" -> "مثلاً Kathmandu, Tokyo, Nepal"; else -> "e.g. Kathmandu, Tokyo, Nepal" }) },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                    focusedBorderColor = WorldGold, unfocusedBorderColor = WorldMuted,
                    focusedLabelColor = WorldGold, unfocusedLabelColor = WorldMuted,
                    cursorColor = WorldGold
                )
            )
            if (cities.isEmpty()) {
                Text(if (language == "hi") "ऑफ़लाइन शहर सूची लोड हो रही है…" else "Loading offline city list…", color = WorldMuted, fontSize = 12.sp)
            } else if (shownCities.isEmpty()) {
                Text(if (language == "hi") "कोई शहर नहीं मिला। दूसरा नाम खोजें।" else "No city found. Try another name.", color = WorldMuted, fontSize = 12.sp)
            }
            shownCities.forEach { city ->
                val time = remember(tick, city.timeZoneId) {
                    runCatching { ZonedDateTime.now(ZoneId.of(city.timeZoneId)) }.getOrNull()
                }
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(city.name, color = Color.White, fontWeight = FontWeight.SemiBold)
                        Text(city.countryName(language) + " · " + city.timeZoneId, color = WorldMuted, fontSize = 10.sp, softWrap = true)
                        if (time != null) Text(time.format(datePattern), color = WorldMuted, fontSize = 10.sp)
                    }
                    Text(time?.format(timePattern) ?: "--:--", color = WorldGold, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
                if (city != shownCities.lastOrNull()) Divider(color = Color(0xFF293750), thickness = 1.dp)
            }
            if (matchingCities.size > shownCities.size) {
                TextButton(onClick = { visibleCount = (visibleCount + 20).coerceAtMost(matchingCities.size) }, modifier = Modifier.align(Alignment.End)) {
                    Text(if (language == "hi") "और शहर दिखाएँ" else "Show more cities", color = WorldGold)
                }
            }
            if (search.isBlank()) {
                TextButton(onClick = { expanded = !expanded; visibleCount = 40 }, modifier = Modifier.align(Alignment.End)) {
                    Text(if (expanded) {
                        if (language == "hi") "मुख्य शहर दिखाएँ" else "Show popular cities"
                    } else {
                        if (language == "hi") "और शहर ब्राउज़ करें" else "Browse more cities"
                    }, color = WorldGold)
                }
            }
            Text(
                if (language == "hi") "ऑफ़लाइन शहर डेटाबेस · GeoNames · ${cities.size} शहर" else "Offline city database · GeoNames · ${cities.size} cities",
                color = WorldMuted, fontSize = 10.sp
            )
        }
    }
}

private data class PlacePoint(val name: String, val country: String, val lat: Double, val lon: Double, val displayAddress: String = "")

// Device-local protection: reuse recent searches and avoid bursts to the public geocoder.
// This does not replace a shared backend/proxy for a large multi-user deployment.
private object GlobalPlaceSearchPolicy {
    private const val CACHE_TTL_MS = 10 * 60 * 1000L
    private const val MIN_REQUEST_GAP_MS = 1100L
    private const val MAX_CACHE_ENTRIES = 128
    private val cache = LinkedHashMap<String, Pair<Long, List<PlacePoint>>>(16, 0.75f, true)
    private val requestMutex = Mutex()
    private var lastRequestAt = 0L

    fun getCached(key: String): List<PlacePoint>? = synchronized(cache) {
        val entry = cache[key] ?: return@synchronized null
        if (SystemClock.elapsedRealtime() - entry.first > CACHE_TTL_MS) {
            cache.remove(key)
            null
        } else entry.second
    }

    fun putCached(key: String, places: List<PlacePoint>) = synchronized(cache) {
        cache[key] = SystemClock.elapsedRealtime() to places
        while (cache.size > MAX_CACHE_ENTRIES) {
            val eldest = cache.entries.iterator()
            if (eldest.hasNext()) { eldest.next(); eldest.remove() } else break
        }
    }

    suspend fun <T> withRequestSlot(block: suspend () -> T): T = requestMutex.withLock {
        val elapsed = SystemClock.elapsedRealtime() - lastRequestAt
        if (lastRequestAt != 0L && elapsed < MIN_REQUEST_GAP_MS) {
            delay(MIN_REQUEST_GAP_MS - elapsed)
        }
        lastRequestAt = SystemClock.elapsedRealtime()
        // Keep the mutex for the complete HTTP request, not only until it starts.
        // This prevents simultaneous searches from violating the public geocoder limit.
        block()
    }
}

private suspend fun searchWorldwidePlaces(query: String, language: String, countryCode: String): List<PlacePoint> = withContext(Dispatchers.IO) {
    val normalizedQuery = query.trim().replace(Regex("\\s+"), " ")
    if (normalizedQuery.isBlank()) return@withContext emptyList()
    val normalizedCountry = countryCode.trim().uppercase(Locale.ROOT)
    val cacheKey = normalizedQuery.lowercase(Locale.ROOT) + "|" + language.lowercase(Locale.ROOT) + "|" + normalizedCountry
    GlobalPlaceSearchPolicy.getCached(cacheKey)?.let { return@withContext it }
    GlobalPlaceSearchPolicy.withRequestSlot {
        GlobalPlaceSearchPolicy.getCached(cacheKey)?.let { return@withRequestSlot it }
        val q = URLEncoder.encode(normalizedQuery, "UTF-8")
        val lang = URLEncoder.encode(language.ifBlank { "en" }, "UTF-8")
        val url = URL("https://nominatim.openstreetmap.org/search?q=" + q +
            "&format=jsonv2&addressdetails=1&namedetails=1&limit=20&dedupe=1&countrycodes=" +
            URLEncoder.encode(normalizedCountry.lowercase(Locale.ROOT), "UTF-8") + "&accept-language=" + lang)
        val connection = (url.openConnection() as HttpURLConnection)
        connection.requestMethod = "GET"
        connection.connectTimeout = 7000
        connection.readTimeout = 9000
        connection.instanceFollowRedirects = true
        connection.setRequestProperty("User-Agent", "SmartTools-Android/1.1 (place search)")
        connection.setRequestProperty("Accept", "application/json")
        connection.setRequestProperty("Accept-Language", language.ifBlank { "en" })
        try {
            val responseCode = connection.responseCode
            if (responseCode !in 200..299) {
                connection.errorStream?.close()
                return@withRequestSlot emptyList()
            }
            val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val array = JSONArray(body)
            buildList {
                for (i in 0 until array.length()) {
                    val item = array.optJSONObject(i) ?: continue
                    val lat = item.optString("lat").toDoubleOrNull() ?: continue
                    val lon = item.optString("lon").toDoubleOrNull() ?: continue
                    if (lat !in -90.0..90.0 || lon !in -180.0..180.0) continue
                    val address = item.optJSONObject("address")
                    val displayAddress = item.optString("display_name").takeIf { it.isNotBlank() && it != "null" }.orEmpty()
                    val name = item.optString("name").takeIf { it.isNotBlank() && it != "null" }
                        ?: item.optJSONObject("namedetails")?.optString("name")?.takeIf { it.isNotBlank() && it != "null" }
                        ?: displayAddress.substringBefore(",").takeIf { it.isNotBlank() }
                        ?: normalizedQuery
                    val country = address?.optString("country")?.takeIf { it.isNotBlank() && it != "null" } ?: "Unknown country"
                    add(PlacePoint(name, country, lat, lon, displayAddress))
                }
            }.distinctBy { (it.lat to it.lon) }.also { places ->
                GlobalPlaceSearchPolicy.putCached(cacheKey, places)
            }
        } finally {
            connection.disconnect()
        }
    }
}

@Composable
fun DirectionFinderCard(language: String = Locale.getDefault().language, selectedCountryCode: String = "NP") {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val placesStore = remember(context) { LocalPlacesStore(context) }
    var savedPlaces by remember { mutableStateOf(placesStore.getAll()) }
    var hasLocationPermission by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED)
    }
    var currentLocation by remember { mutableStateOf<Location?>(null) }
    var locationRefreshToken by remember { mutableIntStateOf(0) }
    var trackingEnabled by remember { mutableStateOf(hasLocationPermission) }
    var locationStatus by remember { mutableStateOf(appText("location_wait", language)) }
    var destination by remember { mutableStateOf<PlacePoint?>(null) }
    // North mode always points to geographic north; destination mode points to the selected place. Both modes share the same live sensor heading.
    var compassMode by remember { mutableStateOf("north") }
    var onlineResults by remember { mutableStateOf(emptyList<PlacePoint>()) }
    var offlineCities by remember { mutableStateOf(emptyList<OfflineCity>()) }
    LaunchedEffect(context, selectedCountryCode) {
        offlineCities = withContext(Dispatchers.IO) { OfflineCityDatabase.load(context, selectedCountryCode) }
    }
    var query by remember { mutableStateOf("") }
    var searchStatus by remember { mutableStateOf(appText("offline_search_hint", language)) }
    LaunchedEffect(selectedCountryCode) {
        destination = null
        onlineResults = emptyList()
        query = ""
        searchStatus = appText("offline_search_hint", language)
    }

    var searching by remember { mutableStateOf(false) }
    val selectedCountryName = remember(language, selectedCountryCode) { Locale("", selectedCountryCode).getDisplayCountry(Locale.forLanguageTag(language)) }
    var azimuth by remember { mutableFloatStateOf(0f) }
    var compassAvailable by remember { mutableStateOf(false) }
    var compassAccuracy by remember { mutableIntStateOf(SensorManager.SENSOR_STATUS_UNRELIABLE) }
    var internetAvailable by remember { mutableStateOf(false) }
    LaunchedEffect(context) {
        val connectivity = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        fun updateConnection() {
            val active = connectivity.activeNetwork
            internetAvailable = active != null &&
                connectivity.getNetworkCapabilities(active)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
        }
        updateConnection()
        while (true) {
            delay(2500)
            updateConnection()
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
        hasLocationPermission = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true || grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (hasLocationPermission) {
            trackingEnabled = true
            searchStatus = appText("location_granted", language)
        } else {
            trackingEnabled = false
            searchStatus = appText("location_denied", language)
        }
    }

    LaunchedEffect(Unit) {
        if (hasLocationPermission) {
            trackingEnabled = true
        } else {
            permissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
        }
    }

    DisposableEffect(context, hasLocationPermission, trackingEnabled, locationRefreshToken) {
        val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        fun acceptLocationFix(candidate: Location): Boolean {
            // Do not let a poor network fix repeatedly replace a precise GPS fix.
            if (!candidate.latitude.isFinite() || !candidate.longitude.isFinite() ||
                candidate.latitude !in -90.0..90.0 || candidate.longitude !in -180.0..180.0 ||
                !candidate.accuracy.isFinite() || candidate.accuracy > 100f ||
                !isLocationFixFresh(candidate.time, System.currentTimeMillis())
            ) return false
            val previous = currentLocation
            if (previous != null && isLocationFixFresh(previous.time, System.currentTimeMillis())) {
                val isOlder = candidate.time < previous.time
                val muchLessAccurate = candidate.accuracy > previous.accuracy * 1.5f &&
                    candidate.time - previous.time < 10_000L
                if (isOlder || muchLessAccurate) return false
            }
            currentLocation = candidate
            return true
        }
        val listener = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                if (!acceptLocationFix(location)) return
                val source = if (location.provider == LocationManager.GPS_PROVIDER) "GPS" else "अन्य Location provider"
                locationStatus = when {
                    location.accuracy > 50f -> appText("gps_source_weak", language).replace("{source}", source).replace("{accuracy}", location.accuracy.toInt().toString())
                    location.accuracy > 20f -> appText("gps_source_medium", language).replace("{source}", source).replace("{accuracy}", location.accuracy.toInt().toString())
                    else -> appText("gps_source_good", language).replace("{source}", source).replace("{accuracy}", location.accuracy.toInt().toString())
                }
            }
        }
        if (hasLocationPermission && trackingEnabled) {
            val fineGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
            val coarseGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
            if (fineGranted || coarseGranted) {
                try {
                    val enabledProviders = locationManager.getProviders(true)
                    val allowedProviders = buildList {
                        if (fineGranted && LocationManager.GPS_PROVIDER in enabledProviders) add(LocationManager.GPS_PROVIDER)
                        if ((fineGranted || coarseGranted) && LocationManager.NETWORK_PROVIDER in enabledProviders) add(LocationManager.NETWORK_PROVIDER)
                        // Android 12+ may expose the fused provider even when GPS is weak or indoors.
                        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S &&
                            (fineGranted || coarseGranted) &&
                            LocationManager.FUSED_PROVIDER in enabledProviders
                        ) add(LocationManager.FUSED_PROVIDER)
                    }
                    allowedProviders.forEach { provider ->
                        runCatching {
                            locationManager.getLastKnownLocation(provider)?.let { cached ->
                                acceptLocationFix(cached)
                            }
                            // Keep receiving fixes even when the phone is stationary.
                            locationManager.requestLocationUpdates(provider, 2000L, 0f, listener)
                            // Actively request a fresh one-shot location on Android 11+.
                            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                                locationManager.getCurrentLocation(provider, null, context.mainExecutor) { fresh ->
                                    if (fresh != null && acceptLocationFix(fresh)) {
                                        val source = if (fresh.provider == LocationManager.GPS_PROVIDER) "GPS" else "Network"
                                        locationStatus = appText("gps_source_good", language)
                                            .replace("{source}", source)
                                            .replace("{accuracy}", fresh.accuracy.toInt().toString())
                                    }
                                }
                            }
                        }
                    }
                    locationStatus = when {
                        allowedProviders.isEmpty() -> appText("location_enable_phone", language)
                        currentLocation != null -> appText("last_location", language)
                        else -> appText("gps_fix", language)
                    }
                } catch (_: SecurityException) {
                    locationStatus = appText("location_permission_missing", language)
                } catch (_: Exception) {
                    locationStatus = appText("location_service_missing", language)
                }
            }
        } else if (!hasLocationPermission) {
            locationStatus = appText("location_denied", language)
        } else {
            locationStatus = appText("gps_disabled", language)
        }
        onDispose { runCatching { locationManager.removeUpdates(listener) } }
    }

    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(context, lifecycleOwner) {
        val manager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val rotationVector = manager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        val accelerometer = manager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val magnetometer = manager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)
        compassAvailable = rotationVector != null || (accelerometer != null && magnetometer != null)

        val gravity = FloatArray(3)
        val magnetic = FloatArray(3)
        // Keep the smoothing accumulator inside this sensor registration. Reading Compose
        // state from this long-lived listener would capture the initial value forever.
        var smoothedAzimuth = azimuth
        var hasHeadingSample = false
        var lastRotationVectorAt = 0L
        var hasGravity = false
        var hasMagnetic = false
        val rotationMatrix = FloatArray(9)
        val remappedMatrix = FloatArray(9)
        val orientation = FloatArray(3)

        fun publishHeading(rawAzimuth: Float) {
            if (!rawAzimuth.isFinite()) return
            val target = ((rawAzimuth % 360f) + 360f) % 360f
            if (!hasHeadingSample) {
                smoothedAzimuth = target
                hasHeadingSample = true
                azimuth = target
                return
            }
            // Circular low-pass filtering avoids jitter at 0°/360° without slowing real turns excessively.
            val delta = ((target - smoothedAzimuth + 540f) % 360f) - 180f
            if (abs(delta) < 0.8f) return
            smoothedAzimuth = (smoothedAzimuth + delta * 0.16f + 360f) % 360f
            azimuth = smoothedAzimuth
        }

        fun screenAxes(): Pair<Int, Int> {
            @Suppress("DEPRECATION")
            val displayRotation = (context.getSystemService(Context.WINDOW_SERVICE) as WindowManager).defaultDisplay.rotation
            return when (displayRotation) {
                android.view.Surface.ROTATION_90 -> SensorManager.AXIS_Y to SensorManager.AXIS_MINUS_X
                android.view.Surface.ROTATION_180 -> SensorManager.AXIS_MINUS_X to SensorManager.AXIS_MINUS_Y
                android.view.Surface.ROTATION_270 -> SensorManager.AXIS_MINUS_Y to SensorManager.AXIS_X
                else -> SensorManager.AXIS_X to SensorManager.AXIS_Y
            }
        }

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                // Ignore samples explicitly marked unreliable; they can cause sudden
                // north jumps when the phone is near magnetic interference.
                if (event.accuracy == SensorManager.SENSOR_STATUS_UNRELIABLE) {
                    compassAccuracy = event.accuracy
                    return
                }
                if (event.accuracy >= SensorManager.SENSOR_STATUS_ACCURACY_LOW) {
                    compassAccuracy = event.accuracy
                }
                when (event.sensor.type) {
                    Sensor.TYPE_ROTATION_VECTOR -> {
                        SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                        val axes = screenAxes()
                        SensorManager.remapCoordinateSystem(rotationMatrix, axes.first, axes.second, remappedMatrix)
                        SensorManager.getOrientation(remappedMatrix, orientation)
                        publishHeading(Math.toDegrees(orientation[0].toDouble()).toFloat())
                    }
                    Sensor.TYPE_ACCELEROMETER -> {
                        for (i in 0..2) gravity[i] = gravity[i] * 0.88f + event.values[i] * 0.12f
                        hasGravity = true
                        updateFallbackHeading()
                    }
                    Sensor.TYPE_MAGNETIC_FIELD -> {
                        for (i in 0..2) magnetic[i] = magnetic[i] * 0.88f + event.values[i] * 0.12f
                        hasMagnetic = true
                        updateFallbackHeading()
                    }
                }
            }

            private fun updateFallbackHeading() {
                // The fallback is used only on devices without a rotation-vector sensor.
                // Never switch between two live heading streams: that creates apparent
                // direction reversals on devices with intermittent rotation-vector updates.
                if (rotationVector == null && hasGravity && hasMagnetic &&
                    SensorManager.getRotationMatrix(rotationMatrix, null, gravity, magnetic)
                ) {
                    val axes = screenAxes()
                    SensorManager.remapCoordinateSystem(rotationMatrix, axes.first, axes.second, remappedMatrix)
                    SensorManager.getOrientation(remappedMatrix, orientation)
                    publishHeading(Math.toDegrees(orientation[0].toDouble()).toFloat())
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
                if (sensor?.type == Sensor.TYPE_ROTATION_VECTOR ||
                    (rotationVector == null && sensor?.type == Sensor.TYPE_MAGNETIC_FIELD)
                ) {
                    compassAccuracy = accuracy
                }
            }
        }

        var sensorsRegistered = false
        fun registerSensors() {
            if (sensorsRegistered) return
            // Use exactly one heading source. Rotation vector is preferred; the
            // accelerometer + magnetometer pair is registered only when it is absent.
            val registered = if (rotationVector != null) {
                manager.registerListener(listener, rotationVector, SensorManager.SENSOR_DELAY_UI)
            } else {
                val gravityRegistered = accelerometer?.let {
                    manager.registerListener(listener, it, SensorManager.SENSOR_DELAY_UI)
                } ?: false
                val magneticRegistered = magnetometer?.let {
                    manager.registerListener(listener, it, SensorManager.SENSOR_DELAY_UI)
                } ?: false
                gravityRegistered && magneticRegistered
            }
            sensorsRegistered = registered
            compassAvailable = registered
        }

        val lifecycleObserver = androidx.lifecycle.LifecycleEventObserver { _, event ->
            when (event) {
                androidx.lifecycle.Lifecycle.Event.ON_RESUME -> registerSensors()
                androidx.lifecycle.Lifecycle.Event.ON_PAUSE -> {
                    manager.unregisterListener(listener)
                    sensorsRegistered = false
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(lifecycleObserver)
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)) {
            registerSensors()
        }
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
            manager.unregisterListener(listener)
            sensorsRegistered = false
        }
    }

    LaunchedEffect(currentLocation?.time, trackingEnabled) {
        while (trackingEnabled && currentLocation != null) {
            delay(5000)
            val fix = currentLocation ?: break
            if (System.currentTimeMillis() - fix.time > 30000L) {
                locationStatus = appText("gps_stale", language)
            }
        }
    }

        // Offline suggestions follow the selected country. Typed online searches are worldwide.
        val filtered = remember(offlineCities, query, language, selectedCountryCode) {
            val term = query.trim()
            offlineCities.asSequence()
                .filter { it.countryCode.equals(selectedCountryCode, ignoreCase = true) }
                .filter { city ->
                    term.isBlank() ||
                        city.name.contains(term, true) ||
                        city.asciiName.contains(term, true) ||
                        city.alternateNames.contains(term, true) ||
                        city.countryCode.contains(term, true) ||
                        city.countryName(language).contains(term, true)
                }
                .sortedWith(compareBy<OfflineCity>(
                    { if (it.name.equals(term, true) || it.asciiName.equals(term, true)) 0 else 1 },
                    { if (it.name.startsWith(term, true) || it.asciiName.startsWith(term, true)) 0 else 1 },
                    { it.name }
                ))
                .take(12)
                .map { PlacePoint(it.name, it.countryName(language), it.latitude, it.longitude) }
                .toList()
        }
    val targetLocation = destination?.let {
        Location("destination").apply { latitude = it.lat; longitude = it.lon }
    }
    // A stale GPS fix must not be presented as a live position or used for true-north correction.
    val locationFix = currentLocation?.takeIf { isLocationFixFresh(it.time, System.currentTimeMillis()) }
    val hasTrueNorthReference = locationFix != null
    val distanceAndBearing = if (locationFix != null && targetLocation != null) {
        locationFix.distanceTo(targetLocation) / 1000.0 to
            locationFix.bearingTo(targetLocation).let { (it + 360f) % 360f }
    } else null
    val distanceKm = distanceAndBearing?.first
    val bearing = distanceAndBearing?.second
    val magneticDeclination = locationFix?.let { fix ->
        runCatching {
            GeomagneticField(fix.latitude.toFloat(), fix.longitude.toFloat(), fix.altitude.toFloat(), fix.time).declination
        }.getOrDefault(0f)
    } ?: 0f
    // The phone sensor is magnetic; apply declination only while the GPS reference is fresh.
    val trueHeading = normalizeHeading(azimuth + magneticDeclination)
    val displayedHeading = if (hasTrueNorthReference) trueHeading else normalizeHeading(azimuth)
    val relativeArrow = bearing?.let { relativeBearingDegrees(it, trueHeading) } ?: 0f
    val alignmentError = abs(relativeArrow)
    val phoneDirection = compassPoint(displayedHeading)
    val alignmentColor = when {
        bearing == null -> WorldGold
        alignmentError <= 10f -> Color(0xFF35D07F)
        alignmentError >= 25f -> Color(0xFFFF5B62)
        else -> Color(0xFFFFC04D)
    }
    // Without a usable location fix, the sensor reports magnetic north, not true north.
    val northReference = if (hasTrueNorthReference) "True North" else "Magnetic North"
    // Cardinal abbreviations are language-neutral and avoid showing Hindi labels in other locales.
    val directionName = if (compassMode == "destination" && bearing != null) compassPoint(bearing) else phoneDirection
    var compassRotationTarget by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(compassMode, bearing, displayedHeading, relativeArrow) {
        val requested = if (compassMode == "destination" && bearing != null) relativeArrow else -displayedHeading
        val shortestDelta = ((requested - compassRotationTarget + 540f) % 360f) - 180f
        compassRotationTarget += shortestDelta
    }
    val animatedCompassRotation by animateFloatAsState(
        targetValue = compassRotationTarget,
        animationSpec = tween(durationMillis = 90),
        label = "compass-needle"
    )

    Card(colors = CardDefaults.cardColors(containerColor = WorldPanel), shape = RoundedCornerShape(22.dp)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Explore, null, tint = WorldGold, modifier = Modifier.size(28.dp))
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(appText("direction", language), color = WorldGold, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp)
                    Text(appText("direction_sub", language), color = WorldMuted, fontSize = 12.sp)
                    Text(selectedCountryName, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            val countrySavedPlaces = savedPlaces.filter { it.country.equals(selectedCountryName, true) || it.country.equals(selectedCountryCode, true) }
            if (countrySavedPlaces.isNotEmpty()) {
                Text(appText("saved_places", language), color = WorldGold, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                countrySavedPlaces.forEach { saved ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        TextButton(
                            onClick = {
                                destination = PlacePoint(saved.name, saved.country, saved.latitude, saved.longitude, saved.displayAddress)
                                compassMode = "destination"
                                searchStatus = appText("saved_place_selected", language)
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text(saved.name + ", " + saved.country, color = Color.White) }
                        IconButton(onClick = {
                            placesStore.delete(saved)
                            savedPlaces = placesStore.getAll()
                            if (destination?.lat == saved.latitude && destination?.lon == saved.longitude) destination = null
                        }) { Icon(Icons.Default.Delete, contentDescription = when (language) { "hi" -> "सेव की गई जगह हटाएँ"; "ne" -> "सेभ गरिएको ठाउँ हटाउनुहोस्"; "bn" -> "সংরক্ষিত স্থান সরান"; "ur" -> "محفوظ جگہ ہٹائیں"; else -> "Remove saved place" }, tint = WorldMuted) }
                    }
                }
            }
            Text(
                if (internetAvailable) {
                    when (language) {
                        "hi" -> "ऑनलाइन: रोड मैप और सड़क का रूट बाहरी मैप ऐप में खुलेगा।"
                        "ne" -> "अनलाइन: सडक नक्सा र मार्ग बाहिरी नक्सा एपमा खुल्नेछ।"
                        "bn" -> "অনলাইন: রাস্তার মানচিত্র ও রুট বাইরের ম্যাপ অ্যাপে খুলবে।"
                        "ur" -> "آن لائن: سڑک کا نقشہ اور راستہ بیرونی میپ ایپ میں کھلے گا۔"
                        else -> "ONLINE: Road map and turn-by-turn route open in your maps app."
                    }
                } else {
                    when (language) {
                        "hi" -> "ऑफलाइन: GPS + कम्पास से सीधी दूरी और दिशा उपलब्ध। रोड मैप के लिए इंटरनेट चाहिए।"
                        "ne" -> "अफलाइन: GPS + कम्पासबाट सीधा दूरी र दिशा उपलब्ध। सडक नक्साका लागि इन्टरनेट चाहिन्छ।"
                        "bn" -> "অফলাইন: GPS + কম্পাসে সরাসরি দূরত্ব ও দিক পাওয়া যাবে। রাস্তার মানচিত্রে ইন্টারনেট লাগবে।"
                        "ur" -> "آف لائن: GPS اور کمپاس سے سیدھا فاصلہ اور سمت دستیاب ہے۔ سڑک کے نقشے کے لیے انٹرنیٹ چاہیے۔"
                        else -> "OFFLINE: GPS + compass straight-line distance and direction are available. Road maps need internet."
                    }
                },
                color = if (internetAvailable) Color(0xFF75D69A) else WorldGold,
                fontSize = 11.sp,
                softWrap = true
            )
            if (!hasLocationPermission) {
                Text(appText("location_permission", language), color = WorldMuted, fontSize = 12.sp)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        if (!hasLocationPermission) {
                            permissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                        } else {
                            trackingEnabled = !trackingEnabled
                        }
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.LocationOn, null)
                    Spacer(Modifier.width(6.dp))
                    Text(if (trackingEnabled) appText("stop_gps", language) else appText("start_gps", language))
                }
                if (trackingEnabled) {
                    OutlinedButton(onClick = { currentLocation = null; locationRefreshToken++; locationStatus = appText("searching_location", language) }) {
                        Text(appText("refresh", language))
                    }
                }
            }
            Text(locationStatus, color = if (locationFix == null || !trackingEnabled) WorldGold else Color(0xFF75D69A), fontSize = 12.sp, softWrap = true)
            var searchRequestId by remember { mutableIntStateOf(0) }
            var placeSearchJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
            fun searchDestination(searchText: String = query) {
                val searchTerm = searchText.trim().replace(Regex("\\s+"), " ")
                if (searchTerm.isBlank()) return
                placeSearchJob?.cancel()
                val requestId = ++searchRequestId
                searching = true
                onlineResults = emptyList()
                destination = null
                searchStatus = when (language) {
                    "hi" -> "पूरी दुनिया में जगह खोजी जा रही है…"
                    "ne" -> "विश्वभर ठाउँ खोजिँदैछ…"
                    else -> "Searching places worldwide…"
                }
                placeSearchJob = scope.launch {
                    try {
                        val results = try {
                            searchWorldwidePlaces(searchTerm, language, selectedCountryCode)
                        } catch (cancelled: kotlinx.coroutines.CancellationException) {
                            throw cancelled
                        } catch (_: Exception) {
                            emptyList()
                        }
                        val resolved = if (results.isNotEmpty()) results else withContext(Dispatchers.IO) {
                            if (!Geocoder.isPresent()) emptyList() else {
                                @Suppress("DEPRECATION")
                                runCatching {
                                    Geocoder(context, Locale.forLanguageTag(language)).getFromLocationName(searchTerm, 20).orEmpty()
                                        .filter { it.latitude.isFinite() && it.longitude.isFinite() }
                                        .filter { it.countryCode.equals(selectedCountryCode, ignoreCase = true) }
                                        .map { address ->
                                            PlacePoint(address.featureName?.takeIf { it.isNotBlank() } ?: searchTerm,
                                                address.countryName ?: "Unknown country", address.latitude, address.longitude,
                                                listOfNotNull(address.subLocality, address.locality, address.adminArea, address.countryName)
                                                    .filter { it.isNotBlank() }.distinct().joinToString(", "))
                                        }
                                }.getOrDefault(emptyList())
                            }
                        }.distinctBy { it.lat to it.lon }.take(20)
                        if (requestId == searchRequestId && query.trim().replace(Regex("\\s+"), " ") == searchTerm) {
                            onlineResults = resolved
                            destination = if (resolved.size == 1) resolved.first() else null
                            if (resolved.size == 1) compassMode = "destination"
                            searchStatus = when {
                                resolved.isEmpty() -> when (language) {
                                    "hi" -> "जगह नहीं मिली। शहर के साथ राज्य या देश का नाम भी लिखकर खोजें।"
                                    "ne" -> "स्थान भेटिएन। सहरसँगै प्रदेश वा देशको नाम पनि लेखेर खोज्नुहोस्।"
                                    else -> "No place found. Try adding the state, region, or country."
                                }
                                resolved.size == 1 -> appText("destination_compass", language)
                                else -> when (language) {
                                    "hi" -> "कई जगहें मिलीं—सूची से सही जगह चुनें।"
                                    "ne" -> "धेरै स्थान भेटिए—सूचीबाट सही स्थान छान्नुहोस्।"
                                    else -> "Multiple places found — choose the correct result."
                                }
                            }
                        }
                    } catch (cancelled: kotlinx.coroutines.CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        if (requestId == searchRequestId) searchStatus = appText("online_search_unavailable", language)
                    } finally {
                        if (requestId == searchRequestId) searching = false
                    }
                }
            }
            OutlinedTextField(
                value = query, onValueChange = {
                    query = it
                    destination = null
                    onlineResults = emptyList()
                },
                modifier = Modifier.fillMaxWidth(), singleLine = true,
                label = { Text(appText("destination_hint", language)) },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { searchDestination() }),
                trailingIcon = {
                    IconButton(enabled = query.isNotBlank() && !searching, onClick = { searchDestination() }) {
                        if (searching) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                        else Icon(Icons.Default.Search, null)
                    }
                }
            )
            Text(appText("offline_places", language) + if (offlineCities.isNotEmpty()) " · ${offlineCities.count { it.countryCode.equals(selectedCountryCode, true) }}" else "", color = WorldGold, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
            onlineResults.forEach { place ->
                TextButton(onClick = {
                    destination = place
                    compassMode = "destination"
                    query = place.name
                    searchStatus = appText("destination_compass", language)
                }, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.Start) {
                        Text(place.name, color = if (destination == place) WorldGold else Color.White, fontWeight = FontWeight.SemiBold)
                        Text(place.displayAddress.ifBlank { place.country }, color = WorldMuted, fontSize = 11.sp, maxLines = 2)
                    }
                    if (destination == place) Text(appText("selected", language), color = WorldGold, fontSize = 10.sp)
                }
            }
            filtered.take(6).forEach { place ->
                TextButton(onClick = { destination = place; compassMode = "destination"; query = place.name; searchStatus = appText("offline_place_selected", language).replace("{place}", "${place.name}, ${place.country}") }, modifier = Modifier.fillMaxWidth()) {
                    Text("${place.name}, ${place.country}", color = if (destination == place) WorldGold else Color.White)
                    Spacer(Modifier.weight(1f))
                    if (destination == place) Text(appText("selected", language), color = WorldGold, fontSize = 10.sp)
                }
            }
            Text(searchStatus, color = WorldMuted, fontSize = 11.sp, softWrap = true)
            // Explicitly separate the two compass jobs: geographic north or a selected destination.
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (compassMode == "north") {
                    Button(onClick = { compassMode = "north" }, modifier = Modifier.weight(1f)) {
                        Text(if (language == "hi") "उत्तर दिशा" else if (language == "ne") "उत्तर दिशा" else "North")
                    }
                } else {
                    OutlinedButton(onClick = { compassMode = "north" }, modifier = Modifier.weight(1f)) {
                        Text(if (language == "hi") "उत्तर दिशा" else if (language == "ne") "उत्तर दिशा" else "North")
                    }
                }
                if (compassMode == "destination") {
                    Button(onClick = { compassMode = "destination" }, enabled = destination != null, modifier = Modifier.weight(1f)) {
                        Text(if (language == "hi") "चुनी जगह" else if (language == "ne") "छानिएको स्थान" else "Destination")
                    }
                } else {
                    OutlinedButton(onClick = { if (destination != null) compassMode = "destination" }, enabled = destination != null, modifier = Modifier.weight(1f)) {
                        Text(if (language == "hi") "चुनी जगह" else if (language == "ne") "छानिएको स्थान" else "Destination")
                    }
                }
            }
            // Always-visible compass: it works from the phone sensor even without GPS or a selected destination.
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.size(112.dp).background(WorldInk, RoundedCornerShape(56.dp)), contentAlignment = Alignment.Center) {
                    Text("N", color = WorldGold, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.TopCenter).padding(top = 7.dp), fontSize = 12.sp)
                    Text("S", color = WorldMuted, modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 7.dp), fontSize = 12.sp)
                    Text("W", color = WorldMuted, modifier = Modifier.align(Alignment.CenterStart).padding(start = 7.dp), fontSize = 12.sp)
                    Text("E", color = WorldMuted, modifier = Modifier.align(Alignment.CenterEnd).padding(end = 7.dp), fontSize = 12.sp)
                    Icon(
                        Icons.Default.Navigation,
                        contentDescription = "Direction to selected place",
                        tint = alignmentColor,
                        modifier = Modifier.size(58.dp).graphicsLayer(rotationZ = animatedCompassRotation)
                    )
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(if (compassMode == "destination" && destination != null) (directionName ?: phoneDirection) else phoneDirection, color = WorldGold, fontSize = 19.sp, fontWeight = FontWeight.Bold, maxLines = 2)
                    Text(if (compassMode == "north") "North: ${compassPoint(displayedHeading)} · Phone: $phoneDirection · ${displayedHeading.toInt()}° · $northReference" else "Target: ${destination?.name ?: "—"} · Phone: $phoneDirection · ${displayedHeading.toInt()}° · $northReference", color = Color(0xFF9FE3FF), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    if (compassAccuracy == SensorManager.SENSOR_STATUS_UNRELIABLE || compassAccuracy == SensorManager.SENSOR_STATUS_ACCURACY_LOW) {
                        Text(if (language == "hi") "दिशा की सटीकता कम है—फोन को धीरे-धीरे 8 की आकृति में घुमाकर कैलिब्रेट करें।" else "Low sensor accuracy — slowly move the phone in a figure-eight to calibrate.", color = WorldGold, fontSize = 11.sp)
                    }
                    Text(
                        when {
                            destination == null -> "किसी जगह का नाम खोजें; कंपास तब भी चालू रहेगा।"
                            distanceKm != null -> String.format(Locale.US, "%.2f km दूर", distanceKm)
                            else -> appText("need_gps", language)
                        },
                        color = Color.White,
                        fontSize = 13.sp,
                        softWrap = true
                    )
                    if (bearing != null) Text(appText("bearing_note", language).replace("{bearing}", bearing.toInt().toString()), color = WorldMuted, fontSize = 11.sp)
                }
            }
            Text(appText("compass_note", language), color = WorldMuted, fontSize = 11.sp)
            Text("Place search: OpenStreetMap contributors · © OpenStreetMap", color = WorldMuted, fontSize = 10.sp)
            destination?.let { selectedDestination ->
                Divider(color = Color(0xFF34435F))
                Text("${appText("destination_label", language)} ${selectedDestination.name}, ${selectedDestination.country}", color = Color.White, fontWeight = FontWeight.Bold, softWrap = true)
                if (selectedDestination.displayAddress.isNotBlank()) Text(selectedDestination.displayAddress, color = WorldMuted, fontSize = 11.sp, softWrap = true)
                Text(String.format(Locale.US, "Coordinates: %.6f, %.6f", selectedDestination.lat, selectedDestination.lon), color = WorldMuted, fontSize = 11.sp)
                OutlinedButton(
                    onClick = {
                        val place = selectedDestination
                        val saved = SavedPlace(place.name, place.country, place.lat, place.lon, place.displayAddress)
                        if (placesStore.save(saved)) {
                            savedPlaces = placesStore.getAll()
                            searchStatus = appText("place_saved", language)
                        } else searchStatus = appText("place_save_failed", language)
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(appText("save_place", language)) }
                OutlinedButton(
                    enabled = internetAvailable,
                    onClick = {
                        val place = destination ?: return@OutlinedButton
                        // Use only a fresh fix as the fallback route origin; never route from stale coordinates.
                        val origin = locationFix
                        val navigationUri = android.net.Uri.parse("google.navigation:q=${place.lat},${place.lon}&mode=d")
                        val navigationIntent = android.content.Intent(android.content.Intent.ACTION_VIEW, navigationUri)
                        val opened = runCatching { context.startActivity(navigationIntent) }.isSuccess
                        if (!opened) {
                            val originQuery = origin?.let { "&origin=${it.latitude},${it.longitude}" } ?: "&origin=My+Location"
                            val webUri = android.net.Uri.parse("https://www.google.com/maps/dir/?api=1${originQuery}&destination=${place.lat},${place.lon}&travelmode=driving")
                            runCatching { context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, webUri)) }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        when (language) {
                            "hi" -> "फोन की GPS लोकेशन से रोड मैप और रास्ता खोलें"
                            "ne" -> "फोनको GPS स्थानबाट सडक नक्सा र मार्ग खोल्नुहोस्"
                            "bn" -> "ফোনের GPS অবস্থান থেকে রাস্তার মানচিত্র ও পথ খুলুন"
                            "ur" -> "فون کی GPS لوکیشن سے سڑک کا نقشہ اور راستہ کھولیں"
                            else -> "Open road map from phone GPS location"
                        }
                    )
                }
            }
            if (!compassAvailable) Text(appText("no_sensor", language), color = WorldGold, fontSize = 11.sp)
        }
    }
}
