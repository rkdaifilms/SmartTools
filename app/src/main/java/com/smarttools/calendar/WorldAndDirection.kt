package com.smarttools.calendar

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.GeomagneticField
import android.view.WindowManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.LocationOn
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
import java.util.Locale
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
fun WorldClockCard(language: String = Locale.getDefault().language) {
    var tick by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var expanded by remember { mutableStateOf(false) }
    var search by remember { mutableStateOf("") }
    val context = LocalContext.current
    val displayLocale = remember(language) { Locale.forLanguageTag(language) }
    val datePattern = remember(displayLocale) { DateTimeFormatter.ofPattern("EEE, dd MMM", displayLocale) }
    val timePattern = remember(displayLocale) { DateTimeFormatter.ofPattern("HH:mm:ss", displayLocale) }
    val online = remember(tick) {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = cm.activeNetwork
        network != null && cm.getNetworkCapabilities(network)?.let { it.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) && it.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) } == true
    }
    LaunchedEffect(Unit) {
        while (true) {
            tick = System.currentTimeMillis()
            delay(1000)
        }
    }
    val matchingZones = remember(search) {
        if (search.isBlank()) worldTimeZones else worldTimeZones.filter { zone ->
            zone.contains(search.trim(), ignoreCase = true) ||
                zone.substringAfterLast('/').replace('_', ' ').contains(search.trim(), ignoreCase = true)
        }
    }
    val shownZones = if (expanded || search.isNotBlank()) matchingZones else matchingZones.take(5)
    Card(colors = CardDefaults.cardColors(containerColor = WorldPanel), shape = RoundedCornerShape(22.dp)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(appText("world", language), color = WorldGold, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.5.sp)
                    Text(appText("world_sub", language), color = WorldMuted, fontSize = 12.sp)
                }
                Icon(if (online) Icons.Default.Wifi else Icons.Default.WifiOff, null, tint = if (online) Color(0xFF75D69A) else WorldGold)
                Text(if (online) appText("online", language) else appText("offline", language), color = if (online) Color(0xFF75D69A) else WorldGold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text(when (language) { "hi" -> "शहर या टाइम ज़ोन खोजें"; "ne" -> "सहर वा समय क्षेत्र खोज्नुहोस्"; "bn" -> "শহর বা সময় অঞ্চল খুঁজুন"; "ur" -> "شہر یا ٹائم زون تلاش کریں"; else -> "Search city or time zone" }) },
                placeholder = { Text(when (language) { "hi" -> "जैसे Kathmandu, Tokyo, America"; "ne" -> "जस्तै Kathmandu, Tokyo, America"; "bn" -> "যেমন Kathmandu, Tokyo, America"; "ur" -> "مثلاً Kathmandu, Tokyo, America"; else -> "e.g. Kathmandu, Tokyo, America" }) },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                    focusedBorderColor = WorldGold, unfocusedBorderColor = WorldMuted,
                    focusedLabelColor = WorldGold, unfocusedLabelColor = WorldMuted,
                    cursorColor = WorldGold
                )
            )
            Text(when (language) {
                "hi" -> "${worldTimeZones.size} टाइम ज़ोन उपलब्ध · फोन का टाइम-ज़ोन डेटाबेस"
                "ne" -> "${worldTimeZones.size} समय क्षेत्र उपलब्ध · फोनको समय क्षेत्र डाटाबेस"
                "bn" -> "${worldTimeZones.size}টি সময় অঞ্চল · ফোনের টাইম-জোন ডেটাবেস"
                "ur" -> "${worldTimeZones.size} ٹائم زون دستیاب · فون کا ٹائم زون ڈیٹابیس"
                else -> "${worldTimeZones.size} available time zones · device time-zone database"
            }, color = WorldMuted, fontSize = 11.sp)
            shownZones.forEach { zoneId ->
                val time = remember(tick, zoneId) { ZonedDateTime.now(ZoneId.of(zoneId)) }
                val cityName = zoneId.substringAfterLast('/').replace('_', ' ')
                Row(Modifier.fillMaxWidth().background(WorldInk, RoundedCornerShape(14.dp)).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(cityName, color = Color.White, fontWeight = FontWeight.SemiBold)
                        Text(zoneId + " · " + time.format(datePattern), color = WorldMuted, fontSize = 11.sp)
                    }
                    Text(time.format(timePattern), color = WorldGold, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
            }
            if (matchingZones.isEmpty()) {
                Text(when (language) {
                    "hi" -> "कोई टाइम ज़ोन नहीं मिला। शहर या क्षेत्र का नाम आज़माएँ।"
                    "ne" -> "समय क्षेत्र भेटिएन। सहर वा क्षेत्रको नाम प्रयास गर्नुहोस्।"
                    "bn" -> "কোনো সময় অঞ্চল মেলেনি। শহর বা অঞ্চলের নাম চেষ্টা করুন।"
                    "ur" -> "کوئی ٹائم زون نہیں ملا۔ شہر یا خطے کا نام آزمائیں۔"
                    else -> "No matching time zone. Try a city or region name."
                }, color = WorldMuted, fontSize = 12.sp)
            }
            TextButton(onClick = { expanded = !expanded }, modifier = Modifier.align(Alignment.End)) {
                Text(when (language) {
                    "hi" -> if (expanded) "कम टाइम ज़ोन दिखाएँ" else "सभी टाइम ज़ोन दिखाएँ"
                    "ne" -> if (expanded) "कम समय क्षेत्र देखाउनुहोस्" else "सबै समय क्षेत्र देखाउनुहोस्"
                    "bn" -> if (expanded) "কম সময় অঞ্চল দেখান" else "সব সময় অঞ্চল দেখান"
                    "ur" -> if (expanded) "کم ٹائم زون دکھائیں" else "تمام ٹائم زون دکھائیں"
                    else -> if (expanded) "Show fewer time zones" else "Show all time zones"
                }, color = WorldGold)
            }
            Text(when (language) {
                "hi" -> "फोन की घड़ी और टाइम-ज़ोन डेटाबेस का उपयोग होता है; ऑफलाइन भी काम करता है।"
                "ne" -> "फोनको घडी र समय क्षेत्र डाटाबेस प्रयोग हुन्छ; अफलाइन पनि चल्छ।"
                "bn" -> "ফোনের ঘড়ি ও টাইম-জোন ডেটাবেস ব্যবহার করে; অফলাইনেও চলে।"
                "ur" -> "فون کی گھڑی اور ٹائم زون ڈیٹابیس استعمال ہوتا ہے؛ آف لائن بھی کام کرتا ہے۔"
                else -> appText("world_note", language)
            }, color = WorldMuted, fontSize = 11.sp)
        }
    }
}

private data class PlacePoint(val name: String, val country: String, val lat: Double, val lon: Double)
private val offlinePlaces = listOf(
    PlacePoint("Kathmandu", "Nepal", 27.7172, 85.3240),
    PlacePoint("Pokhara", "Nepal", 28.2096, 83.9856),
    PlacePoint("Butwal", "Nepal", 27.7006, 83.4484),
    PlacePoint("Lumbini", "Nepal", 27.4833, 83.2767),
    PlacePoint("Biratnagar", "Nepal", 26.4525, 87.2718),
    PlacePoint("New Delhi", "India", 28.6139, 77.2090),
    PlacePoint("Mumbai", "India", 19.0760, 72.8777),
    PlacePoint("Dhaka", "Bangladesh", 23.8103, 90.4125),
    PlacePoint("Islamabad", "Pakistan", 33.6844, 73.0479),
    PlacePoint("Dubai", "UAE", 25.2048, 55.2708),
    PlacePoint("Singapore", "Singapore", 1.3521, 103.8198),
    PlacePoint("Tokyo", "Japan", 35.6762, 139.6503),
    PlacePoint("London", "United Kingdom", 51.5072, -0.1276),
    PlacePoint("New York", "USA", 40.7128, -74.0060),
    PlacePoint("Sydney", "Australia", -33.8688, 151.2093)
)

@Composable
fun DirectionFinderCard(language: String = Locale.getDefault().language) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val placesStore = remember(context) { LocalPlacesStore(context) }
    var savedPlaces by remember { mutableStateOf(placesStore.getAll()) }
    var hasLocationPermission by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED)
    }
    var currentLocation by remember { mutableStateOf<Location?>(null) }
    var trackingEnabled by remember { mutableStateOf(hasLocationPermission) }
    var locationStatus by remember { mutableStateOf(appText("location_wait", language)) }
    var destination by remember { mutableStateOf<PlacePoint?>(null) }
    var query by remember { mutableStateOf("") }
    var searchStatus by remember { mutableStateOf(appText("offline_search_hint", language)) }
    var searching by remember { mutableStateOf(false) }
    var azimuth by remember { mutableFloatStateOf(0f) }
    var compassAvailable by remember { mutableStateOf(false) }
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

    DisposableEffect(context, hasLocationPermission, trackingEnabled) {
        val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val listener = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                currentLocation = location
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
                    }
                    allowedProviders.forEach { provider ->
                        runCatching {
                            locationManager.getLastKnownLocation(provider)?.let { cached ->
                                if (currentLocation == null || cached.time > currentLocation!!.time) currentLocation = cached
                            }
                            locationManager.requestLocationUpdates(provider, 10000L, 10f, listener)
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

    DisposableEffect(context, trackingEnabled) {
        val manager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val sensor = manager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        compassAvailable = sensor != null
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val matrix = FloatArray(9)
                val orientation = FloatArray(3)
                SensorManager.getRotationMatrixFromVector(matrix, event.values)
                val remapped = FloatArray(9)
                @Suppress("DEPRECATION")
                val rotation = (context.getSystemService(Context.WINDOW_SERVICE) as WindowManager).defaultDisplay.rotation
                val axes = when (rotation) {
                    android.view.Surface.ROTATION_90 -> SensorManager.AXIS_Y to SensorManager.AXIS_MINUS_X
                    android.view.Surface.ROTATION_180 -> SensorManager.AXIS_MINUS_X to SensorManager.AXIS_MINUS_Y
                    android.view.Surface.ROTATION_270 -> SensorManager.AXIS_MINUS_Y to SensorManager.AXIS_X
                    else -> SensorManager.AXIS_X to SensorManager.AXIS_Y
                }
                SensorManager.remapCoordinateSystem(matrix, axes.first, axes.second, remapped)
                SensorManager.getOrientation(remapped, orientation)
                azimuth = ((Math.toDegrees(orientation[0].toDouble()).toFloat() + 360f) % 360f)
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }
        if (sensor != null && trackingEnabled) manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
        onDispose { manager.unregisterListener(listener) }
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

        val filtered = offlinePlaces.filter { it.name.contains(query, true) || it.country.contains(query, true) }
    val targetLocation = destination?.let {
        Location("destination").apply { latitude = it.lat; longitude = it.lon }
    }
    val distanceKm = if (currentLocation != null && targetLocation != null) currentLocation!!.distanceTo(targetLocation!!) / 1000.0 else null
    val bearing = if (currentLocation != null && targetLocation != null) currentLocation!!.bearingTo(targetLocation!!).let { (it + 360f) % 360f } else null
    val magneticDeclination = currentLocation?.let { fix ->
        runCatching {
            GeomagneticField(fix.latitude.toFloat(), fix.longitude.toFloat(), fix.altitude.toFloat(), fix.time).declination
        }.getOrDefault(0f)
    } ?: 0f
    val trueHeading = (azimuth + magneticDeclination + 360f) % 360f
    val relativeArrow = if (bearing != null) bearing - trueHeading else 0f
    val alignmentError = abs(((relativeArrow + 540f) % 360f) - 180f)
    val alignmentColor = when {
        bearing == null -> WorldGold
        alignmentError <= 10f -> Color(0xFF35D07F)
        alignmentError >= 25f -> Color(0xFFFF5B62)
        else -> Color(0xFFFFC04D)
    }
    val directionName = bearing?.let { b ->
        when (((b + 22.5f) / 45f).toInt() % 8) {
            0 -> "उत्तर"; 1 -> "उत्तर-पूर्व"; 2 -> "पूर्व"; 3 -> "दक्षिण-पूर्व"
            4 -> "दक्षिण"; 5 -> "दक्षिण-पश्चिम"; 6 -> "पश्चिम"; else -> "उत्तर-पश्चिम"
        }
    }

    Card(colors = CardDefaults.cardColors(containerColor = WorldPanel), shape = RoundedCornerShape(22.dp)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Explore, null, tint = WorldGold, modifier = Modifier.size(28.dp))
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(appText("direction", language), color = WorldGold, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp)
                    Text(appText("direction_sub", language), color = WorldMuted, fontSize = 12.sp)
                }
            }
            if (savedPlaces.isNotEmpty()) {
                Text(appText("saved_places", language), color = WorldGold, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                savedPlaces.forEach { saved ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        TextButton(
                            onClick = {
                                destination = PlacePoint(saved.name, saved.country, saved.latitude, saved.longitude)
                                searchStatus = appText("saved_place_selected", language)
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text(saved.name + ", " + saved.country, color = Color.White) }
                        IconButton(onClick = {
                            placesStore.delete(saved)
                            savedPlaces = placesStore.getAll()
                            if (destination?.lat == saved.latitude && destination?.lon == saved.longitude) destination = null
                        }) { Icon(Icons.Default.Delete, contentDescription = "सेव की गई जगह हटाएँ", tint = WorldMuted) }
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
                    OutlinedButton(onClick = { currentLocation = null; locationStatus = appText("searching_location", language) }) {
                        Text(appText("refresh", language))
                    }
                }
            }
            Text(locationStatus, color = if (currentLocation == null || !trackingEnabled) WorldGold else Color(0xFF75D69A), fontSize = 12.sp, softWrap = true)
            fun searchDestination(searchText: String = query) {
                val searchTerm = searchText.trim()
                if (searchTerm.isBlank() || searching) return
                val exactOffline = offlinePlaces.firstOrNull {
                    it.name.equals(searchTerm, ignoreCase = true) ||
                        (it.name + ", " + it.country).equals(searchTerm, ignoreCase = true)
                }
                if (exactOffline != null) {
                    destination = exactOffline
                    searchStatus = appText("destination_selected", language).replace("{place}", "${exactOffline.name}, ${exactOffline.country}")
                    return
                }
                searching = true
                scope.launch {
                    try {
                        val address = withContext(Dispatchers.IO) {
                            if (!Geocoder.isPresent()) null else {
                                @Suppress("DEPRECATION")
                                Geocoder(context, Locale.getDefault()).getFromLocationName(searchTerm, 1)?.firstOrNull()
                            }
                        }
                        if (query.trim() == searchTerm) {
                            if (address != null) {
                                destination = PlacePoint(
                                    address.featureName?.takeIf { it.isNotBlank() } ?: searchTerm,
                                    address.countryName ?: "Search result",
                                    address.latitude, address.longitude
                                )
                                searchStatus = appText("destination_compass", language)
                            } else searchStatus = appText("place_not_found", language)
                        }
                    } catch (_: Exception) {
                        if (query.trim() == searchTerm) {
                            searchStatus = appText("online_search_unavailable", language)
                        }
                    } finally { searching = false }
                }
            }
            LaunchedEffect(query) {
                val typed = query.trim()
                if (typed.length >= 3) {
                    delay(700)
                    if (typed == query.trim()) {
                        while (searching && typed == query.trim()) delay(100)
                        if (typed == query.trim()) searchDestination(typed)
                    }
                }
            }
            OutlinedTextField(
                value = query, onValueChange = {
                    query = it
                    destination = null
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
            Text(appText("offline_places", language), color = WorldGold, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
            filtered.take(6).forEach { place ->
                TextButton(onClick = { destination = place; searchStatus = appText("offline_place_selected", language).replace("{place}", "${place.name}, ${place.country}") }, modifier = Modifier.fillMaxWidth()) {
                    Text("${place.name}, ${place.country}", color = if (destination == place) WorldGold else Color.White)
                    Spacer(Modifier.weight(1f))
                    if (destination == place) Text(appText("selected", language), color = WorldGold, fontSize = 10.sp)
                }
            }
            Text(searchStatus, color = WorldMuted, fontSize = 11.sp, softWrap = true)
            if (destination != null) {
                Divider(color = Color(0xFF34435F))
                Text("${appText("destination_label", language)} ${destination!!.name}, ${destination!!.country}", color = Color.White, fontWeight = FontWeight.Bold, softWrap = true)
                OutlinedButton(
                    onClick = {
                        val place = destination!!
                        val saved = SavedPlace(place.name, place.country, place.lat, place.lon)
                        if (placesStore.save(saved)) {
                            savedPlaces = placesStore.getAll()
                            searchStatus = appText("place_saved", language)
                        } else searchStatus = appText("place_save_failed", language)
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(appText("save_place", language)) }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(Modifier.size(96.dp).background(WorldInk, RoundedCornerShape(48.dp)), contentAlignment = Alignment.Center) {
                        Text("N", color = WorldGold, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.TopCenter).padding(top = 6.dp), fontSize = 12.sp)
                        Text("S", color = WorldMuted, modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 6.dp), fontSize = 12.sp)
                        Text("W", color = WorldMuted, modifier = Modifier.align(Alignment.CenterStart).padding(start = 6.dp), fontSize = 12.sp)
                        Text("E", color = WorldMuted, modifier = Modifier.align(Alignment.CenterEnd).padding(end = 6.dp), fontSize = 12.sp)
                        Icon(Icons.Default.Explore, null, tint = alignmentColor, modifier = Modifier.size(48.dp).graphicsLayer(rotationZ = relativeArrow))
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(directionName ?: "दिशा की प्रतीक्षा…", color = WorldGold, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 2, softWrap = true)
                        Text(if (distanceKm != null) String.format(Locale.US, "%.2f km", distanceKm) else appText("need_gps", language), color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 2, softWrap = true)
                        Text(if (bearing != null) appText("bearing_note", language).replace("{bearing}", bearing.toInt().toString()) else appText("waiting_signal", language), color = WorldMuted, fontSize = 11.sp, softWrap = true)
                        if (bearing != null) Text(
                            when {
                                alignmentError <= 10f -> "● सही दिशा में — आगे बढ़ें"
                                alignmentError >= 25f -> "● दिशा मिलाएँ — फोन को रंगीन तीर की ओर घुमाएँ"
                                else -> "● लगभग सही — थोड़ा और घुमाएँ"
                            },
                            color = alignmentColor, fontSize = 11.sp, fontWeight = FontWeight.Bold
                        )
                    }
                }
                Text(appText("compass_note", language), color = WorldMuted, fontSize = 11.sp)
                OutlinedButton(
                    enabled = internetAvailable,
                    onClick = {
                        val place = destination ?: return@OutlinedButton
                        val origin = currentLocation
                        val navigationUri = if (origin != null) {
                            android.net.Uri.parse("google.navigation:q=${place.lat},${place.lon}&mode=d")
                        } else {
                            android.net.Uri.parse("google.navigation:q=${place.lat},${place.lon}&mode=d")
                        }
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
