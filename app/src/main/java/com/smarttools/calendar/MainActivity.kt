package com.smarttools.calendar

import android.app.Activity
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.Manifest
import android.content.Intent
import android.content.Context
import android.content.ClipData
import android.content.ClipboardManager
import android.content.pm.PackageManager
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.net.Uri
import coil.compose.AsyncImage
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.TextRange
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.ImeAction
import android.widget.Toast
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.core.content.ContextCompat
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.appopen.AppOpenAd
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import androidx.compose.foundation.border
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale
import java.util.LinkedHashMap
import java.util.Currency
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.google.android.gms.tasks.Task
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import org.json.JSONObject
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions
import com.google.mlkit.nl.translate.TranslateLanguage
import java.net.HttpURLConnection
import java.net.URL
import io.github.sanamhub.nepdate.NepaliDate
import io.github.sanamhub.nepdate.Lang
import io.github.sanamhub.nepdate.patro.Patro

private const val CALENDAR_BANNER_AD_UNIT_ID = "ca-app-pub-4754305181729175/1707441980"
private const val CALENDAR_INTERSTITIAL_AD_UNIT_ID = "ca-app-pub-4754305181729175/6216844273"
private const val WATCH_WALLPAPER_REWARDED_AD_UNIT_ID = "ca-app-pub-4754305181729175/8041750190"
private const val CALENDAR_APP_OPEN_AD_UNIT_ID = "ca-app-pub-4754305181729175/9710055086"

private fun loadCalendarInterstitial(activity: Activity, onLoaded: (InterstitialAd?) -> Unit) {
    InterstitialAd.load(
        activity,
        CALENDAR_INTERSTITIAL_AD_UNIT_ID,
        AdRequest.Builder().build(),
        object : InterstitialAdLoadCallback() {
            override fun onAdLoaded(ad: InterstitialAd) {
                Log.i("CalendarAds", "Interstitial loaded")
                onLoaded(ad)
            }
            override fun onAdFailedToLoad(error: LoadAdError) {
                Log.e("CalendarAds", "Interstitial failed: code=${error.code}, domain=${error.domain}, message=${error.message}")
                onLoaded(null)
            }
        }
    )
}

private val Ink = Color(0xFF10172A)
private val Panel = Color(0xFF1B2740)
private val Accent = Color(0xFFFFB84D)
private val Muted = Color(0xFF9EABC2)

private val InputFace = Color(0xFF111C30)

private fun Modifier.inputDepth(): Modifier {
    val shape = RoundedCornerShape(16.dp)
    return this
        .shadow(9.dp, shape, clip = false)
        .background(InputFace, shape)
        .border(1.dp, Color(0xFF52627D), shape)
}

@Composable
private fun smartInputColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = Color.White,
    unfocusedTextColor = Color.White,
    disabledTextColor = Muted,
    cursorColor = Accent,
    focusedBorderColor = Accent,
    unfocusedBorderColor = Color(0xFF52627D),
    focusedLabelColor = Accent,
    unfocusedLabelColor = Muted,
    focusedContainerColor = Color.Transparent,
    unfocusedContainerColor = Color.Transparent,
    disabledContainerColor = Color.Transparent
)

private val smartInputTextStyle
    @Composable get() = MaterialTheme.typography.bodyLarge.copy(
        color = Color.White,
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        lineHeight = 23.sp
    )


private val runtimeUiTranslations = mutableStateMapOf<String, String>()
private val uiTranslationKeys = listOf(
    "calendar",
    "today",
    "search_country",
    "selected_date",
    "hour",
    "minute",
    "second",
    "speak_time",
    "hourly_chime",
    "photo_clock",
    "choose_theme",
    "speak",
    "translation",
    "from_iso",
    "to_iso",
    "search_language",
    "text_to_translate",
    "regional_calendar_description",
    "calculator",
    "clock",
    "tools",
    "settings",
    "app_language",
    "text_size",
    "privacy",
    "about",
    "done",
    "your_tools",
    "features",
    "fast_simple",
    "history",
    "clear",
    "currency",
    "amount",
    "convert",
    "translator",
    "regional_calendar",
    "world",
    "world_sub",
    "show_less",
    "show_all",
    "world_note",
    "direction",
    "direction_sub",
    "saved_places",
    "location_permission",
    "stop_gps",
    "start_gps",
    "refresh",
    "destination_hint",
    "offline_places",
    "selected",
    "save_place",
    "waiting_direction",
    "need_gps",
    "waiting_signal",
    "compass_note",
    "open_map",
    "no_sensor",
    "calculator_lab",
    "calculator_sub",
    "scientific",
    "expression",
    "calculate",
    "unit_converter",
    "value",
    "convert_units",
    "statistics",
    "numbers_hint",
    "analyze",
    "birthday_calc",
    "birth_date",
    "calculate_age",
    "calendar_reminders",
    "reminder_hint",
    "reminder_name",
    "reminder_time",
    "save_reminder",
    "saved_reminders",
    "birthday_events",
    "birthday_sub",
    "person_name",
    "birth_date_format",
    "save_birthday",
    "no_birthdays",
    "birthday_today",
    "person_name",
    "bearing_note",
    "engineering_tab",
    "statistics_tab",
    "date_tab",
    "category",
    "from",
    "to",
    "functions_note",
    "birth_format_note",
    "calendar_language",
    "calendar_language_note",
    "daily_rates",
    "regional_description",
    "reminder_date_label",
    "reminder_permission_note",
    "reminder_saved_status",
    "reminder_failed_status",
    "reminder_name_required",
    "reminder_time_format",
    "reminder_future_required",
    "reminder_deleted_status",
    "reminder_delete_action",
    "reminder_device_note",
    "birthday_name_required",
    "birthday_date_invalid",
    "birthday_duplicate",
    "birthday_born",
    "birthday_next",
    "birthday_in_days",
    "birthday_delete",
    "birthday_device_note",
    "listen",
    "online",
    "offline",
    "location_wait",
    "offline_search_hint",
    "location_granted",
    "location_denied",
    "location_permission_missing",
    "location_service_missing",
    "location_enable_phone",
    "last_location",
    "gps_fix",
    "gps_disabled",
    "gps_stale",
    "searching_location",
    "saved_place_selected",
    "destination_selected",
    "destination_compass",
    "place_not_found",
    "online_search_unavailable",
    "offline_place_selected",
    "place_saved",
    "place_save_failed",
    "destination_label",
    "gps_source_good",
    "gps_source_medium",
    "gps_source_weak",
    "clock_design",
    "clock_design_note",
    "photo_edit_lock",
    "photo_edit_unlock",
    "photo_edit_active",
    "photo_locked",
    "reset_photo",
    "no_photo",
    "pick_photo",
    "change_photo",
    "delete_photo",
    "photo_saved",
    "photo_save_failed",
    "photo_deleted",
    "apply_wallpaper",
    "check_wallpaper",
    "disable_wallpaper",
    "wallpaper_active",
    "wallpaper_inactive",
    "wallpaper_disabled",
    "wallpaper_disable_failed",
    "current_time_speak",
    "chime_off",
    "chime_permission",
    "chime_enabled",
    "chime_disabled",
    "wallpaper_open_failed",
    "wallpaper_check_active",
    "wallpaper_check_inactive",
    "analog",
    "digital",
    "hourly_announce",
    "photo_dial_note",
    "photo_gesture_note",
    "clock_face_note",
    "live_wallpaper_note",
    "scientific_note",
    "conversation_title",
    "conversation_subtitle",
    "conversation_mode",
    "single_mode",
    "swap",
    "translation_direction",
    "translate_send",
    "offline_translation_note",
    "translation_other_side",
    "ui_back",
    "ui_choose_language",
    "ui_search_languages",
    "ui_close",
    "calendar_system",
    "ui_copy",
    "ui_listen",
    "person_a",
    "person_b",
    "type_or_speak"
)

private suspend fun <T> Task<T>.awaitSmartTools(): T =
    suspendCancellableCoroutine { continuation ->
        addOnSuccessListener { value ->
            if (continuation.isActive) continuation.resume(value)
        }
        addOnFailureListener { failure ->
            if (continuation.isActive) continuation.resumeWithException(failure)
        }
        addOnCanceledListener {
            if (continuation.isActive) continuation.cancel()
        }
    }

internal fun appText(key: String, language: String): String {
    val translations = mapOf(
        "en" to mapOf("ui_back" to "Back", "ui_choose_language" to "Choose app language", "ui_search_languages" to "Search languages", "ui_close" to "Close", "calendar_system" to "Calendar system", "ui_copy" to "Copy", "ui_listen" to "Listen", "person_a" to "Person A", "person_b" to "Person B", "type_or_speak" to "Type here or tap the mic to speak…", "calendar" to "Calendar", "today" to "Today", "search_country" to "Search country", "selected_date" to "SELECTED DATE", "hour" to "HOUR", "minute" to "MINUTE", "second" to "SECOND", "speak_time" to "Speak current time", "hourly_chime" to "Announce time every hour", "photo_clock" to "Your photo clock", "choose_theme" to "Choose your 3D clock theme", "speak" to "Speak", "translation" to "Translation", "from_iso" to "From (ISO code)", "to_iso" to "To (ISO code)", "search_language" to "Search language", "text_to_translate" to "Text to translate", "regional_calendar_description" to "Choose from 200+ countries supported by the global holiday directory. National and regional holidays are shown when available.", "calculator" to "Calculator", "clock" to "Smart Clock", "tools" to "Tools", "settings" to "Settings & Privacy", "app_language" to "App language", "text_size" to "Text size", "privacy" to "Privacy", "about" to "About Calendar Watch & Translator", "done" to "Done", "your_tools" to "Your daily tools,\\none simple place", "features" to "Calendar • Clock • Calculator • Compass • Translator", "fast_simple" to "FAST  •  SIMPLE  •  OFFLINE READY", "history" to "Calculation History", "clear" to "Clear", "currency" to "Currency Converter", "amount" to "Amount", "convert" to "Convert", "translator" to "Translator", "regional_calendar" to "Regional Calendar", "world" to "World Clock", "world_sub" to "Live local time in cities around the world", "show_less" to "Show fewer cities", "show_all" to "Show all cities", "world_note" to "Uses your phone clock and time-zone database; works offline.", "direction" to "Direction Finder", "direction_sub" to "Choose a destination · see direction and distance", "saved_places" to "Places saved on this phone", "location_permission" to "Allow location permission for your current location, direction and distance.", "stop_gps" to "Stop GPS", "start_gps" to "Start GPS", "refresh" to "Refresh", "destination_hint" to "Where to go? Search city / place", "offline_places" to "Available offline places", "selected" to "Selected", "save_place" to "Save this place on phone", "waiting_direction" to "Waiting for direction…", "need_gps" to "GPS location needed for distance", "waiting_signal" to "Waiting for compass / GPS signal", "compass_note" to "This is straight-line distance and compass direction, not road navigation. Keep phone level and calibrate compass.", "open_map" to "Open route in map", "no_sensor" to "Rotation Vector compass sensor is unavailable on this phone; GPS direction and distance may still work.", "calculator_lab" to "Professional Calculator Lab", "calculator_sub" to "Scientific • Engineering • Statistics • Date & birthday", "scientific" to "Advanced scientific expression", "expression" to "Expression", "calculate" to "Calculate", "unit_converter" to "Engineering unit converter", "value" to "Value", "convert_units" to "Convert units", "statistics" to "Statistics & data analysis", "numbers_hint" to "Numbers separated by commas or spaces", "analyze" to "Analyze data", "birthday_calc" to "Date, age & birthday weekday", "birth_date" to "Date of birth", "calculate_age" to "Calculate age & birthday", "calendar_reminders" to "Calendar Events", "reminder_hint" to "Set a phone reminder for the selected date. No internet needed.", "reminder_name" to "Reminder name", "reminder_time" to "Time (24-hour HH:mm)", "save_reminder" to "Save reminder", "saved_reminders" to "Saved reminders", "birthday_events" to "Personal Birthdays", "birthday_sub" to "Save birthdays on this device and see the next upcoming date.", "person_name" to "Person's name", "birth_date_format" to "Birth date (YYYY-MM-DD)", "save_birthday" to "Save birthday", "no_birthdays" to "No birthdays saved yet.", "birthday_today" to "Birthday today!", "person_name" to "Person's name", "bearing_note" to "Destination bearing: {bearing}° · arrow moves as phone rotates", "engineering_tab" to "Engineering", "statistics_tab" to "Statistics", "date_tab" to "Date", "category" to "Category", "from" to "From", "to" to "To", "functions_note" to "Scientific functions; trigonometry uses degrees.", "birth_format_note" to "Enter a birth date in YYYY-MM-DD format.", "calendar_language" to "Calendar Language", "calendar_language_note" to "Choose a language above the Calendar tab to change calendar labels.", "daily_rates" to "Daily reference rates · Cached for 24 hours", "regional_description" to "Public, bank, school and regional holidays are shown when supplied by the source.", "reminder_date_label" to "Date:", "reminder_permission_note" to "Reminder saved, but notification permission is off. Allow it in Settings.", "reminder_saved_status" to "Reminder saved and scheduled on this phone.", "reminder_failed_status" to "The time has passed or the reminder could not be saved.", "reminder_name_required" to "Enter a reminder name.", "reminder_time_format" to "Enter time as HH:mm, for example 09:30.", "reminder_future_required" to "Choose a future date and time.", "reminder_deleted_status" to "Reminder deleted.", "reminder_delete_action" to "Delete reminder", "reminder_device_note" to "Reminders are saved locally. Alarms do not ring while the phone is off; remaining reminders are rescheduled after it turns on.", "birthday_name_required" to "Enter a name.", "birthday_date_invalid" to "Enter a valid past date in YYYY-MM-DD format.", "birthday_duplicate" to "This birthday is already saved.", "birthday_born" to "Born:", "birthday_next" to "Next:", "birthday_in_days" to "In {days} days", "birthday_delete" to "Delete birthday", "birthday_device_note" to "Birthday data stays on this device. Upcoming dates appear in the app; system notifications are not enabled.", "listen" to "Listen", "online" to "ONLINE", "offline" to "OFFLINE", "location_wait" to "Waiting for location…", "offline_search_hint" to "Choose a place from the offline city list or search online.", "location_granted" to "Location permission granted. Starting GPS.", "location_denied" to "Location permission is required for direction and distance.", "location_permission_missing" to "Location permission not granted.", "location_service_missing" to "Location service is unavailable on this device.", "location_enable_phone" to "Turn on phone Location; allow Precise Location for accurate GPS.", "last_location" to "Last known location found · waiting for a new GPS fix…", "gps_fix" to "Searching for GPS fix… Move to an open sky for a better signal.", "gps_disabled" to "GPS is off · location updates are paused to save battery.", "gps_stale" to "No GPS update for 30 seconds · displayed location may be old.", "searching_location" to "Searching for a new GPS location…", "saved_place_selected" to "Saved place selected on this phone.", "destination_selected" to "Destination selected: {place}", "destination_compass" to "Destination selected · compass now points in that direction.", "place_not_found" to "Place not found. Check the name or turn on internet.", "online_search_unavailable" to "Online search is unavailable. Check internet or choose an offline place.", "offline_place_selected" to "Offline place selected: {place}", "place_saved" to "Place saved on this phone.", "place_save_failed" to "Could not save this place.", "destination_label" to "Destination:", "gps_source_good" to "{source} good · accuracy about ±{accuracy} metres", "gps_source_medium" to "{source} moderate · accuracy about ±{accuracy} metres", "gps_source_weak" to "{source} weak · accuracy about ±{accuracy} metres", "clock_design" to "Clock design & photo", "clock_studio_title" to "3D CLOCK STUDIO", "theme_gold" to "Gold", "theme_silver" to "Silver", "theme_neon" to "Neon", "theme_classic" to "Classic", "theme_midnight" to "Midnight", "theme_sport" to "Sport", "clock_design_note" to "Save your photo, clock type and theme together.", "photo_edit_lock" to "Finish photo editing · Lock", "photo_edit_unlock" to "Move / zoom photo", "photo_edit_active" to "Edit mode is on: drag the photo or pinch to zoom. Lock it when finished.", "photo_locked" to "Photo is locked. It will not move while using the app normally.", "reset_photo" to "Reset photo zoom / position", "no_photo" to "No photo selected yet", "pick_photo" to "Choose and save a photo from Gallery", "change_photo" to "Change and save photo", "delete_photo" to "Delete photo", "photo_saved" to "Photo saved in Calendar Watch & Translator.", "photo_save_failed" to "Could not save the photo. Try another image.", "photo_deleted" to "Saved photo deleted.", "apply_wallpaper" to "Apply selected 3D clock as Live Wallpaper", "check_wallpaper" to "Check wallpaper status", "disable_wallpaper" to "Turn off applied clock wallpaper", "wallpaper_active" to "Status: Calendar Watch & Translator clock wallpaper is active.", "wallpaper_inactive" to "Status: Calendar Watch & Translator clock wallpaper is not active.", "wallpaper_disabled" to "Live Wallpaper turned off.", "wallpaper_disable_failed" to "Wallpaper could not be turned off. Choose the default wallpaper in Android Wallpaper settings.", "current_time_speak" to "Speak current time", "chime_off" to "Hourly time announcement is off.", "chime_permission" to "Allow exact alarms on the next screen to announce the time every hour.", "chime_enabled" to "Hourly time announcements are enabled.", "chime_disabled" to "Hourly time announcements are off.", "wallpaper_open_failed" to "Live Wallpaper settings could not be opened on this device.", "wallpaper_check_active" to "Calendar Watch & Translator clock wallpaper is active.", "wallpaper_check_inactive" to "Calendar Watch & Translator clock wallpaper is not active.", "analog" to "Analog", "digital" to "Digital", "hourly_announce" to "Announce time every hour", "photo_dial_note" to "Your selected photo fills the wallpaper behind the 3D clock.", "photo_gesture_note" to "Pinch with two fingers to zoom and drag with one finger · ", "clock_face_note" to "Each theme shows 1–12 numerals, three hands, digital time and date.", "live_wallpaper_note" to "In Android wallpaper preview, choose Set wallpaper → Home screen and lock screen if offered. Lock-screen live wallpaper support depends on your phone maker; PIN/password security stays controlled by Android.", "scientific_note" to "Scientific calculator: +, −, ×, ÷, powers, brackets, percent, square root, sin, cos and tan (degrees). Calculation history is saved on this device.", "conversation_title" to "LIVE CONVERSATION", "conversation_subtitle" to "Speak in your language · hear the translation in the other language", "conversation_mode" to "Conversation", "single_mode" to "Single Translate", "swap" to "Swap languages", "translation_direction" to "Translation direction", "translate_send" to "Translate and send", "offline_translation_note" to "After the model downloads, supported language pairs may translate offline. Speech recognition and voice availability depend on the device. Nepali is not currently included in this ML Kit language list.", "translation_other_side" to "Translation · other language"),
        "hi" to mapOf("ui_back" to "वापस", "ui_choose_language" to "ऐप की भाषा चुनें", "ui_search_languages" to "भाषाएँ खोजें", "ui_close" to "बंद करें", "calendar_system" to "कैलेंडर प्रणाली", "ui_copy" to "कॉपी", "ui_listen" to "सुनें", "person_a" to "व्यक्ति A", "person_b" to "व्यक्ति B", "type_or_speak" to "यहाँ लिखें या माइक दबाकर बोलें…", "calendar" to "कैलेंडर", "today" to "आज", "search_country" to "देश खोजें", "selected_date" to "चुनी हुई तारीख", "hour" to "घंटा", "minute" to "मिनट", "second" to "सेकंड", "speak_time" to "अभी का समय बोलें", "hourly_chime" to "हर घंटे समय सुनाएँ", "photo_clock" to "अपनी फोटो वाली घड़ी", "choose_theme" to "अपनी 3D घड़ी की थीम चुनें", "speak" to "बोलें", "translation" to "अनुवाद", "from_iso" to "से (ISO कोड)", "to_iso" to "तक (ISO कोड)", "search_language" to "भाषा खोजें", "text_to_translate" to "अनुवाद के लिए टेक्स्ट", "regional_calendar_description" to "वैश्विक छुट्टी निर्देशिका में उपलब्ध 200 से अधिक देशों में से चुनें। उपलब्ध राष्ट्रीय और क्षेत्रीय छुट्टियाँ दिखाई जाती हैं।", "calculator" to "कैलकुलेटर", "clock" to "स्मार्ट घड़ी", "tools" to "टूल्स", "settings" to "सेटिंग्स और गोपनीयता", "app_language" to "ऐप की भाषा", "text_size" to "टेक्स्ट का आकार", "privacy" to "गोपनीयता", "about" to "Calendar Watch & Translator के बारे में", "done" to "पूरा", "your_tools" to "आपके रोज़ के टूल्स,\\nएक ही जगह", "features" to "कैलेंडर • घड़ी • कैलकुलेटर • कम्पास • अनुवाद", "fast_simple" to "तेज़ • आसान • ऑफलाइन तैयार", "history" to "गणना का इतिहास", "clear" to "साफ़ करें", "currency" to "मुद्रा कन्वर्टर", "amount" to "राशि", "convert" to "बदलें", "translator" to "अनुवादक", "regional_calendar" to "क्षेत्रीय कैलेंडर", "world" to "विश्व घड़ी", "world_sub" to "दुनिया के शहरों का स्थानीय समय", "show_less" to "कम शहर दिखाएँ", "show_all" to "सभी शहर दिखाएँ", "world_note" to "फोन की घड़ी और टाइमज़ोन से चलता है; ऑफलाइन भी काम करता है।", "direction" to "दिशा खोजक", "direction_sub" to "मंज़िल चुनें · दिशा और दूरी देखें", "saved_places" to "फोन में सेव की गई जगहें", "location_permission" to "वर्तमान जगह, दिशा और दूरी के लिए लोकेशन अनुमति दें।", "stop_gps" to "GPS बंद करें", "start_gps" to "GPS शुरू करें", "refresh" to "रीफ्रेश", "destination_hint" to "कहाँ जाना है? शहर / जगह खोजें", "offline_places" to "ऑफलाइन उपलब्ध जगहें", "selected" to "चुना गया", "save_place" to "इस जगह को फोन में सेव करें", "waiting_direction" to "दिशा की प्रतीक्षा…", "need_gps" to "दूरी के लिए GPS लोकेशन चाहिए", "waiting_signal" to "कम्पास / GPS सिग्नल की प्रतीक्षा", "compass_note" to "यह सीधी दूरी और कम्पास दिशा है, सड़क का रास्ता नहीं। फोन समतल रखें और कम्पास कैलिब्रेट करें।", "open_map" to "मैप में रास्ता खोलें", "no_sensor" to "इस फोन में कम्पास सेंसर उपलब्ध नहीं है; GPS दिशा और दूरी फिर भी दिख सकती है।", "calculator_lab" to "प्रोफेशनल कैलकुलेटर लैब", "calculator_sub" to "साइंटिफिक • इंजीनियरिंग • आँकड़े • तारीख और जन्मदिन", "scientific" to "एडवांस साइंटिफिक एक्सप्रेशन", "expression" to "एक्सप्रेशन", "calculate" to "गणना करें", "unit_converter" to "इंजीनियरिंग यूनिट कन्वर्टर", "value" to "मान", "convert_units" to "इकाई बदलें", "statistics" to "आँकड़े और डेटा विश्लेषण", "numbers_hint" to "अल्पविराम या स्पेस से अलग संख्याएँ", "analyze" to "विश्लेषण करें", "birthday_calc" to "तारीख, उम्र और जन्मदिन का दिन", "birth_date" to "जन्म तिथि", "calculate_age" to "उम्र और जन्मदिन निकालें", "calendar_reminders" to "कैलेंडर कार्यक्रम", "reminder_hint" to "चुनी तारीख के लिए फोन में रिमाइंडर सेट करें। इंटरनेट नहीं चाहिए।", "reminder_name" to "रिमाइंडर का नाम", "reminder_time" to "समय (24-hour HH:mm)", "save_reminder" to "रिमाइंडर सेव करें", "saved_reminders" to "सेव किए गए रिमाइंडर", "birthday_events" to "व्यक्तिगत जन्मदिन", "birthday_sub" to "इस डिवाइस पर जन्मदिन सेव करें और अगली तारीख देखें।", "person_name" to "व्यक्ति का नाम", "birth_date_format" to "जन्म तिथि (YYYY-MM-DD)", "save_birthday" to "जन्मदिन सेव करें", "no_birthdays" to "अभी कोई जन्मदिन सेव नहीं है।", "birthday_today" to "आज जन्मदिन है!", "person_name" to "व्यक्ति का नाम", "bearing_note" to "मंज़िल का कोण: {bearing}° · फोन घुमाने पर तीर दिशा बदलेगा", "engineering_tab" to "इंजीनियरिंग", "statistics_tab" to "आँकड़े", "date_tab" to "तारीख", "category" to "श्रेणी", "from" to "से", "to" to "तक", "functions_note" to "साइंटिफिक फ़ंक्शन; त्रिकोणमिति डिग्री में है।", "birth_format_note" to "जन्म तिथि YYYY-MM-DD प्रारूप में लिखें।", "calendar_language" to "कैलेंडर की भाषा", "calendar_language_note" to "कैलेंडर के लेबल बदलने के लिए Calendar टैब के ऊपर भाषा चुनें।", "daily_rates" to "दैनिक संदर्भ दरें · 24 घंटे कैश", "regional_description" to "स्रोत में उपलब्ध सार्वजनिक, बैंक, स्कूल और क्षेत्रीय छुट्टियाँ दिखाई जाती हैं।", "reminder_date_label" to "तारीख:", "reminder_permission_note" to "रिमाइंडर सेव हुआ, लेकिन नोटिफिकेशन अनुमति बंद है। सेटिंग्स में अनुमति दें।", "reminder_saved_status" to "रिमाइंडर इस फोन में सेव और शेड्यूल हो गया।", "reminder_failed_status" to "समय बीत चुका है या रिमाइंडर सेव नहीं हो पाया।", "reminder_name_required" to "रिमाइंडर का नाम लिखें।", "reminder_time_format" to "समय HH:mm में लिखें, जैसे 09:30।", "reminder_future_required" to "भविष्य की तारीख और समय चुनें।", "reminder_deleted_status" to "रिमाइंडर हटा दिया गया।", "reminder_delete_action" to "रिमाइंडर हटाएँ", "reminder_device_note" to "रिमाइंडर फोन में लोकल सेव होते हैं। फोन बंद होने पर अलार्म नहीं बजेगा; चालू होने पर बाकी रिमाइंडर फिर शेड्यूल होंगे।", "birthday_name_required" to "नाम लिखें।", "birthday_date_invalid" to "YYYY-MM-DD प्रारूप में सही पिछली तारीख लिखें।", "birthday_duplicate" to "यह जन्मदिन पहले से सेव है।", "birthday_born" to "जन्म:", "birthday_next" to "अगला:", "birthday_in_days" to "{days} दिनों में", "birthday_delete" to "जन्मदिन हटाएँ", "birthday_device_note" to "जन्मदिन का डेटा इसी डिवाइस पर रहता है। आने वाली तारीखें ऐप में दिखती हैं; सिस्टम नोटिफिकेशन चालू नहीं हैं।", "listen" to "सुनें", "online" to "ऑनलाइन", "offline" to "ऑफलाइन", "location_wait" to "लोकेशन की प्रतीक्षा…", "offline_search_hint" to "ऑफलाइन शहर सूची से जगह चुनें या ऑनलाइन खोजें।", "location_granted" to "लोकेशन अनुमति मिल गई। GPS शुरू किया जा रहा है।", "location_denied" to "दिशा और दूरी के लिए लोकेशन अनुमति जरूरी है।", "location_permission_missing" to "लोकेशन अनुमति नहीं मिली।", "location_service_missing" to "इस डिवाइस पर लोकेशन सेवा उपलब्ध नहीं है।", "location_enable_phone" to "फोन की लोकेशन चालू करें; सटीक GPS के लिए Precise Location दें।", "last_location" to "पिछली लोकेशन मिली · नए GPS Fix की प्रतीक्षा…", "gps_fix" to "GPS Fix खोज रहे हैं… बेहतर सिग्नल के लिए खुले आसमान में जाएँ।", "gps_disabled" to "GPS बंद है · बैटरी बचाने के लिए लोकेशन अपडेट रुके हैं।", "gps_stale" to "30 सेकंड से GPS अपडेट नहीं मिला · दिखाई गई लोकेशन पुरानी हो सकती है।", "searching_location" to "नई GPS लोकेशन खोजी जा रही है…", "saved_place_selected" to "फोन में सेव की गई जगह चुनी गई।", "destination_selected" to "मंज़िल चुनी गई: {place}", "destination_compass" to "मंज़िल चुनी गई · कम्पास अब उसी दिशा का संकेत देगा।", "place_not_found" to "जगह नहीं मिली। नाम जाँचें या इंटरनेट चालू करें।", "online_search_unavailable" to "ऑनलाइन खोज उपलब्ध नहीं। इंटरनेट जाँचें या ऑफलाइन जगह चुनें।", "offline_place_selected" to "ऑफलाइन जगह चुनी गई: {place}", "place_saved" to "जगह इस फोन में सेव हो गई।", "place_save_failed" to "जगह सेव नहीं हो पाई।", "destination_label" to "मंज़िल:", "gps_source_good" to "{source} अच्छा · सटीकता लगभग ±{accuracy} मीटर", "gps_source_medium" to "{source} मध्यम · सटीकता लगभग ±{accuracy} मीटर", "gps_source_weak" to "{source} कमजोर · सटीकता लगभग ±{accuracy} मीटर", "clock_design" to "घड़ी का डिज़ाइन और फोटो", "clock_studio_title" to "3D घड़ी स्टूडियो", "theme_gold" to "गोल्ड", "theme_silver" to "सिल्वर", "theme_neon" to "नियॉन", "theme_classic" to "क्लासिक", "theme_midnight" to "मिडनाइट", "theme_sport" to "स्पोर्ट", "clock_design_note" to "फोटो, घड़ी का प्रकार और थीम एक साथ सेव करें।", "photo_edit_lock" to "फोटो एडिट पूरा करें · लॉक करें", "photo_edit_unlock" to "फोटो की जगह / ज़ूम बदलें", "photo_edit_active" to "एडिट मोड चालू है: फोटो खिसकाएँ या दो उँगलियों से ज़ूम करें। पूरा होने पर लॉक करें।", "photo_locked" to "फोटो लॉक है। सामान्य इस्तेमाल में यह नहीं हिलेगी।", "reset_photo" to "फोटो का ज़ूम / जगह रीसेट करें", "no_photo" to "अभी कोई फोटो नहीं चुनी गई", "pick_photo" to "गैलरी से फोटो चुनें और सेव करें", "change_photo" to "फोटो बदलें और सेव करें", "delete_photo" to "फोटो हटाएँ", "photo_saved" to "फोटो Calendar Watch & Translator में सेव हो गई है।", "photo_save_failed" to "फोटो सेव नहीं हो पाई। दूसरी फोटो चुनकर देखें।", "photo_deleted" to "सेव की गई फोटो हटा दी गई।", "apply_wallpaper" to "चुनी हुई 3D घड़ी को Live Wallpaper बनाएँ", "check_wallpaper" to "वॉलपेपर की स्थिति", "disable_wallpaper" to "लागू घड़ी वॉलपेपर बंद करें", "wallpaper_active" to "स्थिति: Calendar Watch & Translator घड़ी वॉलपेपर सक्रिय है।", "wallpaper_inactive" to "स्थिति: Calendar Watch & Translator घड़ी वॉलपेपर सक्रिय नहीं है।", "wallpaper_disabled" to "Live Wallpaper बंद कर दिया गया।", "wallpaper_disable_failed" to "वॉलपेपर बंद नहीं हुआ। Android Wallpaper सेटिंग से Default wallpaper चुनें।", "current_time_speak" to "अभी का समय बोलें", "chime_off" to "हर घंटे समय बोलने का विकल्प बंद है।", "chime_permission" to "हर घंटे समय सुनाने के लिए अगली स्क्रीन पर सटीक अलार्म की अनुमति दें।", "chime_enabled" to "हर अगले घंटे समय बोलने की सुविधा चालू है।", "chime_disabled" to "हर घंटे समय बोलने का विकल्प बंद है।", "wallpaper_open_failed" to "इस डिवाइस पर Live Wallpaper सेटिंग नहीं खुल पाई।", "wallpaper_check_active" to "Calendar Watch & Translator घड़ी वॉलपेपर सक्रिय है।", "wallpaper_check_inactive" to "Calendar Watch & Translator घड़ी वॉलपेपर अभी सक्रिय नहीं है।", "analog" to "एनालॉग", "digital" to "डिजिटल", "hourly_announce" to "हर घंटे समय सुनाएँ", "photo_dial_note" to "आपकी चुनी हुई फोटो पूरी स्क्रीन पर 3D घड़ी के पीछे वॉलपेपर में दिखेगी।", "photo_gesture_note" to "दो उँगलियों से ज़ूम करें और एक उँगली से फोटो खिसकाएँ · ", "clock_face_note" to "हर थीम में 1–12 अंक, तीनों सुइयाँ, डिजिटल समय और तारीख दिखेगी।", "live_wallpaper_note" to "Live Wallpaper होम स्क्रीन पर चलता है। फोन पूरी तरह बंद होने पर घड़ी नहीं चलती; लॉक स्क्रीन पर दिखना डिवाइस सपोर्ट पर निर्भर है।", "scientific_note" to "साइंटिफिक कैलकुलेटर: जोड़, घटाव, गुणा, भाग, पावर, ब्रैकेट, प्रतिशत, वर्गमूल, sin, cos और tan (डिग्री)। हिस्ट्री इसी डिवाइस पर सेव होती है।", "conversation_title" to "लाइव बातचीत", "conversation_subtitle" to "अपनी भाषा में बोलें · दूसरी भाषा में अनुवाद सुनें", "conversation_mode" to "बातचीत", "single_mode" to "एकल अनुवाद", "swap" to "भाषाएँ बदलें", "translation_direction" to "अनुवाद की दिशा", "translate_send" to "अनुवाद करके भेजें", "offline_translation_note" to "मॉडल डाउनलोड होने के बाद समर्थित भाषा-जोड़े ऑफलाइन अनुवाद कर सकते हैं। Speech recognition और आवाज़ डिवाइस पर निर्भर हैं। Nepali इस ML Kit सूची में शामिल नहीं है।", "translation_other_side" to "अनुवाद · दूसरी भाषा"),
        "ne" to mapOf("ui_back" to "पछाडि", "ui_choose_language" to "एपको भाषा छान्नुहोस्", "ui_search_languages" to "भाषा खोज्नुहोस्", "ui_close" to "बन्द गर्नुहोस्", "calendar_system" to "पात्रो प्रणाली", "ui_copy" to "प्रतिलिपि", "ui_listen" to "सुन्नुहोस्", "person_a" to "व्यक्ति A", "person_b" to "व्यक्ति B", "type_or_speak" to "यहाँ लेख्नुहोस् वा माइक थिचेर बोल्नुहोस्…", "calendar" to "पात्रो", "today" to "आज", "search_country" to "देश खोज्नुहोस्", "selected_date" to "छानिएको मिति", "hour" to "घण्टा", "minute" to "मिनेट", "second" to "सेकेन्ड", "speak_time" to "अहिलेको समय बोल्नुहोस्", "hourly_chime" to "हरेक घण्टा समय सुनाउनुहोस्", "photo_clock" to "आफ्नो फोटोको घडी", "choose_theme" to "आफ्नो 3D घडीको थिम छान्नुहोस्", "speak" to "बोल्नुहोस्", "translation" to "अनुवाद", "from_iso" to "बाट (ISO कोड)", "to_iso" to "सम्म (ISO कोड)", "search_language" to "भाषा खोज्नुहोस्", "text_to_translate" to "अनुवाद गर्ने पाठ", "regional_calendar_description" to "विश्वव्यापी बिदा निर्देशिकामा उपलब्ध २०० भन्दा बढी देशमध्ये छान्नुहोस्। उपलब्ध राष्ट्रिय र क्षेत्रीय बिदाहरू देखाइन्छन्।", "calculator" to "क्याल्कुलेटर", "clock" to "स्मार्ट घडी", "tools" to "उपकरण", "settings" to "सेटिङ र गोपनीयता", "app_language" to "एपको भाषा", "text_size" to "अक्षरको आकार", "privacy" to "गोपनीयता", "about" to "Calendar Watch & Translator बारेमा", "done" to "सम्पन्न", "your_tools" to "तपाईंका दैनिक उपकरण,\\nएउटै ठाउँमा", "features" to "पात्रो • घडी • क्याल्कुलेटर • कम्पास • अनुवाद", "fast_simple" to "छिटो • सरल • अफलाइन तयार", "history" to "गणनाको इतिहास", "clear" to "मेटाउनुहोस्", "currency" to "मुद्रा रूपान्तरण", "amount" to "रकम", "convert" to "रूपान्तरण", "translator" to "अनुवादक", "regional_calendar" to "क्षेत्रीय पात्रो", "world" to "विश्व घडी", "world_sub" to "विश्वका सहरहरूको स्थानीय समय", "show_less" to "थोरै सहर देखाउनुहोस्", "show_all" to "सबै सहर देखाउनुहोस्", "world_note" to "फोनको घडी र टाइमजोन प्रयोग गर्छ; अफलाइन पनि चल्छ।", "direction" to "दिशा खोजक", "direction_sub" to "गन्तव्य छान्नुहोस् · दिशा र दूरी हेर्नुहोस्", "saved_places" to "फोनमा सुरक्षित स्थानहरू", "location_permission" to "हालको स्थान, दिशा र दूरीका लागि लोकेसन अनुमति दिनुहोस्।", "stop_gps" to "GPS रोक्नुहोस्", "start_gps" to "GPS सुरु गर्नुहोस्", "refresh" to "ताजा गर्नुहोस्", "destination_hint" to "कहाँ जाने? सहर / स्थान खोज्नुहोस्", "offline_places" to "अफलाइन उपलब्ध स्थानहरू", "selected" to "छानिएको", "save_place" to "यो स्थान फोनमा सुरक्षित गर्नुहोस्", "waiting_direction" to "दिशा पर्खँदै…", "need_gps" to "दूरीका लागि GPS स्थान चाहिन्छ", "waiting_signal" to "कम्पास / GPS संकेत पर्खँदै", "compass_note" to "यो सीधा दूरी र कम्पास दिशा हो, सडक मार्ग होइन। फोन समतल राख्नुहोस् र कम्पास मिलाउनुहोस्।", "open_map" to "नक्सामा मार्ग खोल्नुहोस्", "no_sensor" to "यो फोनमा कम्पास सेन्सर छैन; GPS दिशा र दूरी देखिन सक्छ।", "calculator_lab" to "व्यावसायिक क्याल्कुलेटर ल्याब", "calculator_sub" to "वैज्ञानिक • इन्जिनियरिङ • तथ्याङ्क • मिति र जन्मदिन", "scientific" to "उन्नत वैज्ञानिक अभिव्यक्ति", "expression" to "अभिव्यक्ति", "calculate" to "गणना", "unit_converter" to "इन्जिनियरिङ एकाइ रूपान्तरण", "value" to "मान", "convert_units" to "एकाइ बदल्नुहोस्", "statistics" to "तथ्याङ्क विश्लेषण", "numbers_hint" to "अल्पविराम वा खाली ठाउँले छुट्याइएका सङ्ख्या", "analyze" to "विश्लेषण", "birthday_calc" to "मिति, उमेर र जन्मदिनको बार", "birth_date" to "जन्म मिति", "calculate_age" to "उमेर र जन्मदिन गणना", "calendar_reminders" to "पात्रो सम्झना", "reminder_hint" to "छानिएको मितिका लागि फोनमा सम्झना राख्नुहोस्। इन्टरनेट चाहिँदैन।", "reminder_name" to "सम्झनाको नाम", "reminder_time" to "समय (24-hour HH:mm)", "save_reminder" to "सम्झना सुरक्षित", "saved_reminders" to "सुरक्षित सम्झनाहरू", "birthday_events" to "जन्मदिन र व्यक्तिगत कार्यक्रम", "birthday_sub" to "यस उपकरणमा जन्मदिन सुरक्षित गरी अर्को मिति हेर्नुहोस्।", "person_name" to "व्यक्तिको नाम", "birth_date_format" to "जन्म मिति (YYYY-MM-DD)", "save_birthday" to "जन्मदिन सुरक्षित", "no_birthdays" to "अहिलेसम्म जन्मदिन सुरक्षित छैन।", "birthday_today" to "आज जन्मदिन!", "person_name" to "व्यक्तिको नाम", "bearing_note" to "गन्तव्य कोण: {bearing}° · फोन घुमाउँदा तीर बदलिन्छ", "engineering_tab" to "इन्जिनियरिङ", "statistics_tab" to "तथ्याङ्क", "date_tab" to "मिति", "category" to "श्रेणी", "from" to "बाट", "to" to "सम्म", "functions_note" to "वैज्ञानिक कार्यहरू; त्रिकोणमिति डिग्रीमा छ।", "birth_format_note" to "जन्ममिति YYYY-MM-DD ढाँचामा लेख्नुहोस्।", "calendar_language" to "पात्रोको भाषा", "calendar_language_note" to "पात्रोका लेबल बदल्न Calendar ट्याबमाथि भाषा छान्नुहोस्।", "daily_rates" to "दैनिक सन्दर्भ दर · २४ घण्टा क्यास", "regional_description" to "स्रोतमा उपलब्ध सार्वजनिक, बैंक, विद्यालय र क्षेत्रीय बिदाहरू देखाइन्छन्।", "reminder_date_label" to "मिति:", "reminder_permission_note" to "रिमाइन्डर सुरक्षित भयो, तर सूचना अनुमति बन्द छ। सेटिङमा अनुमति दिनुहोस्।", "reminder_saved_status" to "रिमाइन्डर फोनमा सुरक्षित र तालिकाबद्ध भयो।", "reminder_failed_status" to "समय बितिसक्यो वा रिमाइन्डर सुरक्षित हुन सकेन।", "reminder_name_required" to "रिमाइन्डरको नाम लेख्नुहोस्।", "reminder_time_format" to "समय HH:mm ढाँचामा लेख्नुहोस्, जस्तै 09:30।", "reminder_future_required" to "भविष्यको मिति र समय छान्नुहोस्।", "reminder_deleted_status" to "रिमाइन्डर हटाइयो।", "reminder_delete_action" to "रिमाइन्डर हटाउनुहोस्", "reminder_device_note" to "रिमाइन्डर फोनमै सुरक्षित हुन्छन्। फोन बन्द हुँदा अलार्म बज्दैन; फोन खुलेपछि बाँकी रिमाइन्डर फेरि तालिकाबद्ध हुन्छन्।", "birthday_name_required" to "नाम लेख्नुहोस्।", "birthday_date_invalid" to "YYYY-MM-DD ढाँचामा मान्य विगतको मिति लेख्नुहोस्।", "birthday_duplicate" to "यो जन्मदिन पहिले नै सुरक्षित छ।", "birthday_born" to "जन्म:", "birthday_next" to "अर्को:", "birthday_in_days" to "{days} दिनमा", "birthday_delete" to "जन्मदिन हटाउनुहोस्", "birthday_device_note" to "जन्मदिनको डेटा यही उपकरणमा रहन्छ। आगामी मितिहरू एपमा देखिन्छन्; सिस्टम सूचना सक्रिय छैन।", "listen" to "सुन्नुहोस्", "online" to "अनलाइन", "offline" to "अफलाइन", "location_wait" to "स्थान पर्खँदै…", "offline_search_hint" to "अफलाइन सहर सूचीबाट स्थान छान्नुहोस् वा अनलाइन खोज्नुहोस्।", "location_granted" to "स्थान अनुमति प्राप्त भयो। GPS सुरु हुँदैछ।", "location_denied" to "दिशा र दूरीका लागि स्थान अनुमति आवश्यक छ।", "location_permission_missing" to "स्थान अनुमति प्राप्त भएन।", "location_service_missing" to "यस उपकरणमा स्थान सेवा उपलब्ध छैन।", "location_enable_phone" to "फोनको Location खोल्नुहोस्; सही GPS का लागि Precise Location दिनुहोस्।", "last_location" to "अघिल्लो स्थान भेटियो · नयाँ GPS Fix पर्खँदै…", "gps_fix" to "GPS Fix खोज्दै… राम्रो संकेतका लागि खुला आकाशमुनि जानुहोस्।", "gps_disabled" to "GPS बन्द छ · ब्याट्री बचाउन स्थान अपडेट रोकिएको छ।", "gps_stale" to "३० सेकेन्डदेखि GPS अपडेट छैन · देखाइएको स्थान पुरानो हुन सक्छ।", "searching_location" to "नयाँ GPS स्थान खोजिँदै…", "saved_place_selected" to "फोनमा सुरक्षित स्थान छानियो।", "destination_selected" to "गन्तव्य छानियो: {place}", "destination_compass" to "गन्तव्य छानियो · कम्पासले अब त्यही दिशा देखाउँछ।", "place_not_found" to "स्थान भेटिएन। नाम जाँच्नुहोस् वा इन्टरनेट खोल्नुहोस्।", "online_search_unavailable" to "अनलाइन खोज उपलब्ध छैन। इन्टरनेट जाँच्नुहोस् वा अफलाइन स्थान छान्नुहोस्।", "offline_place_selected" to "अफलाइन स्थान छानियो: {place}", "place_saved" to "स्थान फोनमा सुरक्षित भयो।", "place_save_failed" to "स्थान सुरक्षित गर्न सकिएन।", "destination_label" to "गन्तव्य:", "gps_source_good" to "{source} राम्रो · शुद्धता लगभग ±{accuracy} मिटर", "gps_source_medium" to "{source} मध्यम · शुद्धता लगभग ±{accuracy} मिटर", "gps_source_weak" to "{source} कमजोर · शुद्धता लगभग ±{accuracy} मिटर", "clock_design" to "घडीको डिजाइन र फोटो", "clock_studio_title" to "3D घडी स्टुडियो", "theme_gold" to "गोल्ड", "theme_silver" to "सिल्भर", "theme_neon" to "नियोन", "theme_classic" to "क्लासिक", "theme_midnight" to "मिडनाइट", "theme_sport" to "स्पोर्ट", "clock_design_note" to "फोटो, घडीको प्रकार र थिम सँगै सेभ गर्नुहोस्।", "photo_edit_lock" to "फोटो सम्पादन पूरा · लक गर्नुहोस्", "photo_edit_unlock" to "फोटोको स्थान / जुम बदल्नुहोस्", "photo_edit_active" to "सम्पादन मोड चालु छ: फोटो सार्नुहोस् वा दुई औँलाले जुम गर्नुहोस्। सकिएपछि लक गर्नुहोस्।", "photo_locked" to "फोटो लक गरिएको छ। सामान्य प्रयोगमा यो सर्दैन।", "reset_photo" to "फोटोको जुम / स्थान रिसेट गर्नुहोस्", "no_photo" to "अहिलेसम्म फोटो छानिएको छैन", "pick_photo" to "ग्यालरीबाट फोटो छानेर सेभ गर्नुहोस्", "change_photo" to "फोटो बदल्नुहोस् र सेभ गर्नुहोस्", "delete_photo" to "फोटो हटाउनुहोस्", "photo_saved" to "फोटो Calendar Watch & Translator मा सेभ भयो।", "photo_save_failed" to "फोटो सेभ भएन। अर्को फोटो प्रयास गर्नुहोस्।", "photo_deleted" to "सेभ गरिएको फोटो हटाइयो।", "apply_wallpaper" to "छानिएको 3D घडीलाई Live Wallpaper बनाउनुहोस्", "check_wallpaper" to "वालपेपरको अवस्था", "disable_wallpaper" to "लागू गरिएको घडी वालपेपर बन्द गर्नुहोस्", "wallpaper_active" to "अवस्था: Calendar Watch & Translator घडी वालपेपर सक्रिय छ।", "wallpaper_inactive" to "अवस्था: Calendar Watch & Translator घडी वालपेपर सक्रिय छैन।", "wallpaper_disabled" to "Live Wallpaper बन्द गरियो।", "wallpaper_disable_failed" to "वालपेपर बन्द भएन। Android Wallpaper सेटिङमा Default wallpaper छान्नुहोस्।", "current_time_speak" to "अहिलेको समय बोल्नुहोस्", "chime_off" to "हरेक घण्टा समय सुनाउने विकल्प बन्द छ।", "chime_permission" to "हरेक घण्टा समय सुनाउन अर्को स्क्रिनमा सही अलार्म अनुमति दिनुहोस्।", "chime_enabled" to "हरेक घण्टा समय सुनाउने सुविधा चालु छ।", "chime_disabled" to "हरेक घण्टा समय सुनाउने विकल्प बन्द छ।", "wallpaper_open_failed" to "यो उपकरणमा Live Wallpaper सेटिङ खुल्न सकेन।", "wallpaper_check_active" to "Calendar Watch & Translator घडी वालपेपर सक्रिय छ।", "wallpaper_check_inactive" to "Calendar Watch & Translator घडी वालपेपर सक्रिय छैन।", "analog" to "एनालग", "digital" to "डिजिटल", "hourly_announce" to "हरेक घण्टा समय सुनाउनुहोस्", "photo_dial_note" to "तपाईंले छानेको फोटो 3D घडीको पछाडि पूरै वालपेपरमा देखिन्छ।", "photo_gesture_note" to "दुई औँलाले जुम गर्नुहोस् र एक औँलाले फोटो सार्नुहोस् · ", "clock_face_note" to "हरेक थिममा १–१२ अंक, तीन सुई, डिजिटल समय र मिति देखिन्छ।", "live_wallpaper_note" to "Live Wallpaper होम स्क्रिनमा चल्छ। फोन पूर्ण बन्द हुँदा घडी चल्दैन; लक स्क्रिनमा देखिनु उपकरणको समर्थनमा निर्भर हुन्छ।", "scientific_note" to "वैज्ञानिक क्याल्कुलेटर: जोड, घटाउ, गुणा, भाग, घात, कोष्ठक, प्रतिशत, वर्गमूल, sin, cos र tan (डिग्री)। इतिहास यही उपकरणमा सुरक्षित हुन्छ।", "conversation_title" to "प्रत्यक्ष कुराकानी", "conversation_subtitle" to "आफ्नो भाषामा बोल्नुहोस् · अर्को भाषामा अनुवाद सुन्नुहोस्", "conversation_mode" to "कुराकानी", "single_mode" to "एकल अनुवाद", "swap" to "भाषा साट्नुहोस्", "translation_direction" to "अनुवाद दिशा", "translate_send" to "अनुवाद गरेर पठाउनुहोस्", "offline_translation_note" to "मोडेल डाउनलोड भएपछि समर्थित भाषा जोडी अफलाइन अनुवाद हुन सक्छन्। Speech recognition र आवाज उपकरणमा निर्भर हुन्छ। Nepali ML Kit सूचीमा छैन।", "translation_other_side" to "अनुवाद · अर्को भाषा"),
        "bn" to mapOf("ui_back" to "ফিরে যান", "ui_choose_language" to "অ্যাপের ভাষা বেছে নিন", "ui_search_languages" to "ভাষা খুঁজুন", "ui_close" to "বন্ধ করুন", "calendar_system" to "ক্যালেন্ডার পদ্ধতি", "ui_copy" to "কপি", "ui_listen" to "শুনুন", "person_a" to "ব্যক্তি A", "person_b" to "ব্যক্তি B", "type_or_speak" to "এখানে লিখুন বা মাইকে চাপ দিয়ে বলুন…", "calendar" to "ক্যালেন্ডার", "today" to "আজ", "search_country" to "দেশ খুঁজুন", "selected_date" to "নির্বাচিত তারিখ", "hour" to "ঘণ্টা", "minute" to "মিনিট", "second" to "সেকেন্ড", "speak_time" to "বর্তমান সময় বলুন", "hourly_chime" to "প্রতি ঘণ্টায় সময় জানান", "photo_clock" to "আপনার ছবির ঘড়ি", "choose_theme" to "আপনার 3D ঘড়ির থিম বেছে নিন", "speak" to "বলুন", "translation" to "অনুবাদ", "from_iso" to "থেকে (ISO কোড)", "to_iso" to "প্রতি (ISO কোড)", "search_language" to "ভাষা খুঁজুন", "text_to_translate" to "অনুবাদের জন্য লেখা", "regional_calendar_description" to "বিশ্ব ছুটির ডিরেক্টরিতে থাকা ২০০টিরও বেশি দেশ থেকে বেছে নিন। উপলব্ধ জাতীয় ও আঞ্চলিক ছুটি দেখানো হয়।", "calculator" to "ক্যালকুলেটর", "clock" to "স্মার্ট ঘড়ি", "tools" to "টুলস", "settings" to "সেটিংস ও গোপনীয়তা", "app_language" to "অ্যাপের ভাষা", "text_size" to "লেখার আকার", "privacy" to "গোপনীয়তা", "about" to "Calendar Watch & Translator সম্পর্কে", "done" to "সম্পন্ন", "your_tools" to "আপনার দৈনন্দিন টুলস,\\nএক জায়গায়", "features" to "ক্যালেন্ডার • ঘড়ি • ক্যালকুলেটর • কম্পাস • অনুবাদক", "fast_simple" to "দ্রুত • সহজ • অফলাইন প্রস্তুত", "history" to "গণনার ইতিহাস", "clear" to "মুছুন", "currency" to "মুদ্রা রূপান্তরক", "amount" to "পরিমাণ", "convert" to "রূপান্তর", "translator" to "অনুবাদক", "regional_calendar" to "আঞ্চলিক ক্যালেন্ডার", "world" to "বিশ্ব ঘড়ি", "world_sub" to "বিশ্বের শহরগুলোর স্থানীয় সময়", "show_less" to "কম শহর দেখান", "show_all" to "সব শহর দেখান", "world_note" to "ফোনের ঘড়ি ও টাইমজোন ব্যবহার করে; অফলাইনেও চলে।", "direction" to "দিক নির্দেশক", "direction_sub" to "গন্তব্য বেছে নিন · দিক ও দূরত্ব দেখুন", "saved_places" to "ফোনে সংরক্ষিত স্থান", "location_permission" to "বর্তমান অবস্থান, দিক ও দূরত্বের জন্য লোকেশন অনুমতি দিন।", "stop_gps" to "GPS বন্ধ", "start_gps" to "GPS শুরু", "refresh" to "রিফ্রেশ", "destination_hint" to "কোথায় যাবেন? শহর / স্থান খুঁজুন", "offline_places" to "অফলাইনে উপলভ্য স্থান", "selected" to "নির্বাচিত", "save_place" to "এই স্থান ফোনে সংরক্ষণ করুন", "waiting_direction" to "দিকের অপেক্ষায়…", "need_gps" to "দূরত্বের জন্য GPS অবস্থান প্রয়োজন", "waiting_signal" to "কম্পাস / GPS সংকেতের অপেক্ষায়", "compass_note" to "এটি সরলরেখার দূরত্ব ও কম্পাসের দিক, রাস্তার পথ নয়। ফোন সমতল রাখুন ও কম্পাস ক্যালিব্রেট করুন।", "open_map" to "ম্যাপে পথ খুলুন", "no_sensor" to "এই ফোনে কম্পাস সেন্সর নেই; GPS দিক ও দূরত্ব দেখাতে পারে।", "calculator_lab" to "প্রফেশনাল ক্যালকুলেটর ল্যাব", "calculator_sub" to "বিজ্ঞান • ইঞ্জিনিয়ারিং • পরিসংখ্যান • তারিখ ও জন্মদিন", "scientific" to "উন্নত বৈজ্ঞানিক এক্সপ্রেশন", "expression" to "এক্সপ্রেশন", "calculate" to "হিসাব করুন", "unit_converter" to "ইঞ্জিনিয়ারিং একক রূপান্তর", "value" to "মান", "convert_units" to "একক রূপান্তর", "statistics" to "পরিসংখ্যান ও ডেটা বিশ্লেষণ", "numbers_hint" to "কমা বা স্পেস দিয়ে আলাদা সংখ্যা", "analyze" to "বিশ্লেষণ", "birthday_calc" to "তারিখ, বয়স ও জন্মদিনের বার", "birth_date" to "জন্মতারিখ", "calculate_age" to "বয়স ও জন্মদিন হিসাব", "calendar_reminders" to "ক্যালেন্ডার রিমাইন্ডার", "reminder_hint" to "নির্বাচিত তারিখে ফোনে রিমাইন্ডার দিন। ইন্টারনেট লাগে না।", "reminder_name" to "রিমাইন্ডারের নাম", "reminder_time" to "সময় (24-hour HH:mm)", "save_reminder" to "রিমাইন্ডার সংরক্ষণ", "saved_reminders" to "সংরক্ষিত রিমাইন্ডার", "birthday_events" to "জন্মদিন ও ব্যক্তিগত অনুষ্ঠান", "birthday_sub" to "এই ডিভাইসে জন্মদিন সংরক্ষণ করুন এবং পরের তারিখ দেখুন।", "person_name" to "ব্যক্তির নাম", "birth_date_format" to "জন্মতারিখ (YYYY-MM-DD)", "save_birthday" to "জন্মদিন সংরক্ষণ", "no_birthdays" to "এখনও কোনো জন্মদিন সংরক্ষিত নেই।", "birthday_today" to "আজ জন্মদিন!", "person_name" to "ব্যক্তির নাম", "bearing_note" to "গন্তব্যের কোণ: {bearing}° · ফোন ঘোরালে তীর বদলাবে", "engineering_tab" to "ইঞ্জিনিয়ারিং", "statistics_tab" to "পরিসংখ্যান", "date_tab" to "তারিখ", "category" to "বিভাগ", "from" to "থেকে", "to" to "পর্যন্ত", "functions_note" to "বৈজ্ঞানিক ফাংশন; ত্রিকোণমিতি ডিগ্রিতে।", "birth_format_note" to "জন্মতারিখ YYYY-MM-DD বিন্যাসে লিখুন।", "calendar_language" to "ক্যালেন্ডারের ভাষা", "calendar_language_note" to "ক্যালেন্ডারের লেবেল বদলাতে Calendar ট্যাবের উপরে ভাষা নির্বাচন করুন।", "daily_rates" to "দৈনিক রেফারেন্স রেট · ২৪ ঘণ্টা ক্যাশ", "regional_description" to "উৎসে থাকা সরকারি, ব্যাংক, স্কুল ও আঞ্চলিক ছুটি দেখানো হয়।", "reminder_date_label" to "তারিখ:", "reminder_permission_note" to "রিমাইন্ডার সংরক্ষিত হয়েছে, তবে নোটিফিকেশন অনুমতি বন্ধ। সেটিংসে অনুমতি দিন।", "reminder_saved_status" to "রিমাইন্ডার এই ফোনে সংরক্ষিত ও নির্ধারিত হয়েছে।", "reminder_failed_status" to "সময় পেরিয়ে গেছে অথবা রিমাইন্ডার সংরক্ষণ করা যায়নি।", "reminder_name_required" to "রিমাইন্ডারের নাম লিখুন।", "reminder_time_format" to "সময় HH:mm বিন্যাসে লিখুন, যেমন 09:30।", "reminder_future_required" to "ভবিষ্যতের তারিখ ও সময় নির্বাচন করুন।", "reminder_deleted_status" to "রিমাইন্ডার মুছে ফেলা হয়েছে।", "reminder_delete_action" to "রিমাইন্ডার মুছুন", "reminder_device_note" to "রিমাইন্ডার ফোনে স্থানীয়ভাবে সংরক্ষিত হয়। ফোন বন্ধ থাকলে অ্যালার্ম বাজবে না; চালু হলে বাকি রিমাইন্ডার আবার নির্ধারিত হবে।", "birthday_name_required" to "একটি নাম লিখুন।", "birthday_date_invalid" to "YYYY-MM-DD বিন্যাসে সঠিক অতীতের তারিখ লিখুন।", "birthday_duplicate" to "এই জন্মদিন আগে থেকেই সংরক্ষিত।", "birthday_born" to "জন্ম:", "birthday_next" to "পরবর্তী:", "birthday_in_days" to "{days} দিনের মধ্যে", "birthday_delete" to "জন্মদিন মুছুন", "birthday_device_note" to "জন্মদিনের তথ্য এই ডিভাইসেই থাকে। আসন্ন তারিখ অ্যাপে দেখা যায়; সিস্টেম নোটিফিকেশন চালু নয়।", "listen" to "শুনুন", "online" to "অনলাইন", "offline" to "অফলাইন", "location_wait" to "অবস্থানের অপেক্ষা…", "offline_search_hint" to "অফলাইন শহরের তালিকা থেকে স্থান বাছুন বা অনলাইনে খুঁজুন।", "location_granted" to "অবস্থানের অনুমতি পাওয়া গেছে। GPS শুরু হচ্ছে।", "location_denied" to "দিক ও দূরত্বের জন্য অবস্থানের অনুমতি প্রয়োজন।", "location_permission_missing" to "অবস্থানের অনুমতি পাওয়া যায়নি।", "location_service_missing" to "এই ডিভাইসে অবস্থান পরিষেবা নেই।", "location_enable_phone" to "ফোনের Location চালু করুন; নির্ভুল GPS-এর জন্য Precise Location দিন।", "last_location" to "শেষ অবস্থান পাওয়া গেছে · নতুন GPS Fix-এর অপেক্ষা…", "gps_fix" to "GPS Fix খোঁজা হচ্ছে… ভালো সংকেতের জন্য খোলা আকাশের নিচে যান।", "gps_disabled" to "GPS বন্ধ · ব্যাটারি বাঁচাতে অবস্থান আপডেট থামানো হয়েছে।", "gps_stale" to "৩০ সেকেন্ড GPS আপডেট নেই · দেখানো অবস্থান পুরোনো হতে পারে।", "searching_location" to "নতুন GPS অবস্থান খোঁজা হচ্ছে…", "saved_place_selected" to "এই ফোনে সংরক্ষিত স্থান নির্বাচন করা হয়েছে।", "destination_selected" to "গন্তব্য নির্বাচন: {place}", "destination_compass" to "গন্তব্য নির্বাচন হয়েছে · কম্পাস এখন সেই দিক দেখাবে।", "place_not_found" to "স্থান পাওয়া যায়নি। নাম পরীক্ষা করুন বা ইন্টারনেট চালু করুন।", "online_search_unavailable" to "অনলাইন অনুসন্ধান নেই। ইন্টারনেট পরীক্ষা করুন অথবা অফলাইন স্থান বাছুন।", "offline_place_selected" to "অফলাইন স্থান নির্বাচন: {place}", "place_saved" to "স্থানটি ফোনে সংরক্ষিত হয়েছে।", "place_save_failed" to "স্থান সংরক্ষণ করা যায়নি।", "destination_label" to "গন্তব্য:", "gps_source_good" to "{source} ভালো · নির্ভুলতা প্রায় ±{accuracy} মিটার", "gps_source_medium" to "{source} মাঝারি · নির্ভুলতা প্রায় ±{accuracy} মিটার", "gps_source_weak" to "{source} দুর্বল · নির্ভুলতা প্রায় ±{accuracy} মিটার", "clock_design" to "ঘড়ির ডিজাইন ও ছবি", "clock_studio_title" to "3D ঘড়ি স্টুডিও", "theme_gold" to "গোল্ড", "theme_silver" to "সিলভার", "theme_neon" to "নিয়ন", "theme_classic" to "ক্লাসিক", "theme_midnight" to "মিডনাইট", "theme_sport" to "স্পোর্ট", "clock_design_note" to "ছবি, ঘড়ির ধরন ও থিম একসঙ্গে সংরক্ষণ করুন।", "photo_edit_lock" to "ছবি সম্পাদনা শেষ · লক করুন", "photo_edit_unlock" to "ছবির অবস্থান / জুম বদলান", "photo_edit_active" to "এডিট মোড চালু: ছবি সরান বা দুই আঙুলে জুম করুন। শেষ হলে লক করুন।", "photo_locked" to "ছবি লক করা আছে। স্বাভাবিক ব্যবহারে এটি নড়বে না।", "reset_photo" to "ছবির জুম / অবস্থান রিসেট করুন", "no_photo" to "এখনও কোনো ছবি বাছাই করা হয়নি", "pick_photo" to "গ্যালারি থেকে ছবি বেছে সংরক্ষণ করুন", "change_photo" to "ছবি বদলে সংরক্ষণ করুন", "delete_photo" to "ছবি মুছুন", "photo_saved" to "ছবি Calendar Watch & Translator-এ সংরক্ষিত হয়েছে।", "photo_save_failed" to "ছবি সংরক্ষণ করা যায়নি। অন্য ছবি চেষ্টা করুন।", "photo_deleted" to "সংরক্ষিত ছবি মুছে ফেলা হয়েছে।", "apply_wallpaper" to "নির্বাচিত 3D ঘড়ি Live Wallpaper করুন", "check_wallpaper" to "ওয়ালপেপারের অবস্থা দেখুন", "disable_wallpaper" to "চালু ঘড়ির ওয়ালপেপার বন্ধ করুন", "wallpaper_active" to "অবস্থা: Calendar Watch & Translator ঘড়ির ওয়ালপেপার চালু আছে।", "wallpaper_inactive" to "অবস্থা: Calendar Watch & Translator ঘড়ির ওয়ালপেপার চালু নেই।", "wallpaper_disabled" to "Live Wallpaper বন্ধ করা হয়েছে।", "wallpaper_disable_failed" to "ওয়ালপেপার বন্ধ হয়নি। Android Wallpaper সেটিংসে Default wallpaper বেছে নিন।", "current_time_speak" to "এখনকার সময় বলুন", "chime_off" to "প্রতি ঘণ্টায় সময় বলার বিকল্প বন্ধ আছে।", "chime_permission" to "প্রতি ঘণ্টায় সময় ঘোষণার জন্য পরের স্ক্রিনে সঠিক অ্যালার্মের অনুমতি দিন।", "chime_enabled" to "প্রতি ঘণ্টায় সময় ঘোষণার সুবিধা চালু আছে।", "chime_disabled" to "প্রতি ঘণ্টায় সময় ঘোষণার বিকল্প বন্ধ আছে।", "wallpaper_open_failed" to "এই ডিভাইসে Live Wallpaper সেটিংস খোলা যায়নি।", "wallpaper_check_active" to "Calendar Watch & Translator ঘড়ির ওয়ালপেপার চালু আছে।", "wallpaper_check_inactive" to "Calendar Watch & Translator ঘড়ির ওয়ালপেপার চালু নেই।", "analog" to "অ্যানালগ", "digital" to "ডিজিটাল", "hourly_announce" to "প্রতি ঘণ্টায় সময় ঘোষণা করুন", "photo_dial_note" to "আপনার বেছে নেওয়া ছবি 3D ঘড়ির পেছনে পুরো ওয়ালপেপার জুড়ে দেখা যাবে।", "photo_gesture_note" to "দুই আঙুলে জুম করুন এবং এক আঙুলে ছবি সরান · ", "clock_face_note" to "প্রতিটি থিমে ১–১২ সংখ্যা, তিনটি কাঁটা, ডিজিটাল সময় ও তারিখ থাকবে।", "live_wallpaper_note" to "Live Wallpaper হোম স্ক্রিনে চলে। ফোন পুরো বন্ধ থাকলে ঘড়ি চলে না; লক স্ক্রিনে দেখানো ডিভাইসের সমর্থনের ওপর নির্ভর করে।", "scientific_note" to "বৈজ্ঞানিক ক্যালকুলেটর: যোগ, বিয়োগ, গুণ, ভাগ, ঘাত, বন্ধনী, শতাংশ, বর্গমূল, sin, cos ও tan (ডিগ্রি)। হিস্ট্রি এই ডিভাইসে সংরক্ষিত হয়।", "conversation_title" to "লাইভ কথোপকথন", "conversation_subtitle" to "নিজের ভাষায় বলুন · অন্য ভাষায় অনুবাদ শুনুন", "conversation_mode" to "কথোপকথন", "single_mode" to "একক অনুবাদ", "swap" to "ভাষা অদলবদল", "translation_direction" to "অনুবাদের দিক", "translate_send" to "অনুবাদ করে পাঠান", "offline_translation_note" to "মডেল ডাউনলোডের পরে সমর্থিত ভাষার জোড়া অফলাইনে অনুবাদ করতে পারে। Speech recognition ও কণ্ঠস্বর ডিভাইসের ওপর নির্ভর করে। Nepali এই ML Kit তালিকায় নেই।", "translation_other_side" to "অনুবাদ · অন্য ভাষা"),
        "ur" to mapOf("ui_back" to "واپس", "ui_choose_language" to "ایپ کی زبان منتخب کریں", "ui_search_languages" to "زبانیں تلاش کریں", "ui_close" to "بند کریں", "calendar_system" to "کیلنڈر نظام", "ui_copy" to "کاپی", "ui_listen" to "سنیں", "person_a" to "شخص A", "person_b" to "شخص B", "type_or_speak" to "یہاں لکھیں یا مائیک دبا کر بولیں…", "calendar" to "کیلنڈر", "today" to "آج", "search_country" to "ملک تلاش کریں", "selected_date" to "منتخب تاریخ", "hour" to "گھنٹہ", "minute" to "منٹ", "second" to "سیکنڈ", "speak_time" to "موجودہ وقت بولیں", "hourly_chime" to "ہر گھنٹے وقت سنائیں", "photo_clock" to "آپ کی تصویر والی گھڑی", "choose_theme" to "اپنی 3D گھڑی کی تھیم منتخب کریں", "speak" to "بولیں", "translation" to "ترجمہ", "from_iso" to "سے (ISO کوڈ)", "to_iso" to "تک (ISO کوڈ)", "search_language" to "زبان تلاش کریں", "text_to_translate" to "ترجمے کے لیے متن", "regional_calendar_description" to "عالمی تعطیلات کی ڈائریکٹری میں دستیاب 200 سے زیادہ ممالک میں سے منتخب کریں۔ دستیاب قومی اور علاقائی تعطیلات دکھائی جاتی ہیں۔", "calculator" to "کیلکولیٹر", "clock" to "اسمارٹ گھڑی", "tools" to "ٹولز", "settings" to "ترتیبات اور رازداری", "app_language" to "ایپ کی زبان", "text_size" to "متن کا سائز", "privacy" to "رازداری", "about" to "Calendar Watch & Translator کے بارے میں", "done" to "مکمل", "your_tools" to "آپ کے روزمرہ ٹولز،\\nایک ہی جگہ", "features" to "کیلنڈر • گھڑی • کیلکولیٹر • کمپاس • مترجم", "fast_simple" to "تیز • آسان • آف لائن تیار", "history" to "حساب کی سرگزشت", "clear" to "صاف کریں", "currency" to "کرنسی کنورٹر", "amount" to "رقم", "convert" to "تبدیل کریں", "translator" to "مترجم", "regional_calendar" to "علاقائی کیلنڈر", "world" to "عالمی گھڑی", "world_sub" to "دنیا کے شہروں کا مقامی وقت", "show_less" to "کم شہر دکھائیں", "show_all" to "تمام شہر دکھائیں", "world_note" to "فون کی گھڑی اور ٹائم زون استعمال کرتی ہے؛ آف لائن بھی چلتی ہے۔", "direction" to "سمت تلاش کنندہ", "direction_sub" to "منزل منتخب کریں · سمت اور فاصلہ دیکھیں", "saved_places" to "فون میں محفوظ مقامات", "location_permission" to "موجودہ مقام، سمت اور فاصلے کے لیے لوکیشن کی اجازت دیں۔", "stop_gps" to "GPS بند کریں", "start_gps" to "GPS شروع کریں", "refresh" to "تازہ کریں", "destination_hint" to "کہاں جانا ہے؟ شہر / جگہ تلاش کریں", "offline_places" to "آف لائن دستیاب مقامات", "selected" to "منتخب", "save_place" to "یہ جگہ فون میں محفوظ کریں", "waiting_direction" to "سمت کا انتظار…", "need_gps" to "فاصلے کے لیے GPS مقام درکار ہے", "waiting_signal" to "کمپاس / GPS سگنل کا انتظار", "compass_note" to "یہ سیدھا فاصلہ اور کمپاس کی سمت ہے، سڑک کا راستہ نہیں۔ فون سیدھا رکھیں اور کمپاس کیلیبریٹ کریں۔", "open_map" to "نقشے میں راستہ کھولیں", "no_sensor" to "اس فون میں کمپاس سینسر دستیاب نہیں؛ GPS سمت اور فاصلہ دکھا سکتا ہے۔", "calculator_lab" to "پروفیشنل کیلکولیٹر لیب", "calculator_sub" to "سائنسی • انجینئرنگ • شماریات • تاریخ اور سالگرہ", "scientific" to "اعلیٰ سائنسی اظہار", "expression" to "اظہار", "calculate" to "حساب کریں", "unit_converter" to "انجینئرنگ یونٹ کنورٹر", "value" to "قدر", "convert_units" to "اکائیاں تبدیل کریں", "statistics" to "شماریات اور ڈیٹا تجزیہ", "numbers_hint" to "کوما یا خالی جگہ سے الگ اعداد", "analyze" to "تجزیہ کریں", "birthday_calc" to "تاریخ، عمر اور سالگرہ کا دن", "birth_date" to "تاریخ پیدائش", "calculate_age" to "عمر اور سالگرہ معلوم کریں", "calendar_reminders" to "کیلنڈر یاددہانیاں", "reminder_hint" to "منتخب تاریخ کے لیے فون میں یاددہانی لگائیں۔ انٹرنیٹ کی ضرورت نہیں۔", "reminder_name" to "یاددہانی کا نام", "reminder_time" to "وقت (24-hour HH:mm)", "save_reminder" to "یاددہانی محفوظ کریں", "saved_reminders" to "محفوظ یاددہانیاں", "birthday_events" to "سالگرہ اور ذاتی تقریبات", "birthday_sub" to "اس ڈیوائس پر سالگرہ محفوظ کریں اور اگلی تاریخ دیکھیں۔", "person_name" to "شخص کا نام", "birth_date_format" to "تاریخ پیدائش (YYYY-MM-DD)", "save_birthday" to "سالگرہ محفوظ کریں", "no_birthdays" to "ابھی کوئی سالگرہ محفوظ نہیں۔", "birthday_today" to "آج سالگرہ ہے!", "person_name" to "شخص کا نام", "bearing_note" to "منزل کا زاویہ: {bearing}° · فون گھمانے پر تیر بدلے گا", "engineering_tab" to "انجینئرنگ", "statistics_tab" to "شماریات", "date_tab" to "تاریخ", "category" to "قسم", "from" to "سے", "to" to "تک", "functions_note" to "سائنسی فنکشنز؛ مثلثیات ڈگری میں ہے۔", "birth_format_note" to "تاریخ پیدائش YYYY-MM-DD فارمیٹ میں درج کریں۔", "calendar_language" to "کیلنڈر کی زبان", "calendar_language_note" to "کیلنڈر کے لیبل بدلنے کے لیے Calendar ٹیب کے اوپر زبان منتخب کریں۔", "daily_rates" to "روزانہ حوالہ نرخ · 24 گھنٹے کیش", "regional_description" to "ماخذ میں دستیاب سرکاری، بینک، اسکول اور علاقائی تعطیلات دکھائی جاتی ہیں۔", "reminder_date_label" to "تاریخ:", "reminder_permission_note" to "یاددہانی محفوظ ہو گئی، لیکن نوٹیفکیشن اجازت بند ہے۔ سیٹنگز میں اجازت دیں۔", "reminder_saved_status" to "یاددہانی اس فون میں محفوظ اور شیڈول ہو گئی۔", "reminder_failed_status" to "وقت گزر چکا ہے یا یاددہانی محفوظ نہیں ہو سکی۔", "reminder_name_required" to "یاددہانی کا نام درج کریں۔", "reminder_time_format" to "وقت HH:mm فارمیٹ میں درج کریں، مثلاً 09:30۔", "reminder_future_required" to "مستقبل کی تاریخ اور وقت منتخب کریں۔", "reminder_deleted_status" to "یاددہانی حذف کر دی گئی۔", "reminder_delete_action" to "یاددہانی حذف کریں", "reminder_device_note" to "یاددہانیاں فون میں مقامی طور پر محفوظ ہوتی ہیں۔ فون بند ہونے پر الارم نہیں بجے گا؛ دوبارہ آن ہونے پر باقی یاددہانیاں شیڈول ہوں گی۔", "birthday_name_required" to "نام درج کریں۔", "birthday_date_invalid" to "YYYY-MM-DD فارمیٹ میں درست پچھلی تاریخ درج کریں۔", "birthday_duplicate" to "یہ سالگرہ پہلے ہی محفوظ ہے۔", "birthday_born" to "پیدائش:", "birthday_next" to "اگلی:", "birthday_in_days" to "{days} دن میں", "birthday_delete" to "سالگرہ حذف کریں", "birthday_device_note" to "سالگرہ کا ڈیٹا اسی ڈیوائس پر رہتا ہے۔ آنے والی تاریخیں ایپ میں نظر آتی ہیں؛ سسٹم نوٹیفکیشن فعال نہیں۔", "listen" to "سنیں", "online" to "آن لائن", "offline" to "آف لائن", "location_wait" to "مقام کا انتظار…", "offline_search_hint" to "آف لائن شہروں کی فہرست سے جگہ منتخب کریں یا آن لائن تلاش کریں۔", "location_granted" to "مقام کی اجازت مل گئی۔ GPS شروع ہو رہا ہے۔", "location_denied" to "سمت اور فاصلے کے لیے مقام کی اجازت ضروری ہے۔", "location_permission_missing" to "مقام کی اجازت نہیں ملی۔", "location_service_missing" to "اس ڈیوائس پر مقام کی سروس دستیاب نہیں۔", "location_enable_phone" to "فون کی Location آن کریں؛ درست GPS کے لیے Precise Location دیں۔", "last_location" to "پچھلا مقام مل گیا · نئے GPS Fix کا انتظار…", "gps_fix" to "GPS Fix تلاش ہو رہا ہے… بہتر سگنل کے لیے کھلے آسمان تلے جائیں۔", "gps_disabled" to "GPS بند ہے · بیٹری بچانے کے لیے مقام کی اپ ڈیٹس رکی ہیں۔", "gps_stale" to "30 سیکنڈ سے GPS اپ ڈیٹ نہیں · دکھایا گیا مقام پرانا ہو سکتا ہے۔", "searching_location" to "نیا GPS مقام تلاش ہو رہا ہے…", "saved_place_selected" to "فون میں محفوظ جگہ منتخب کی گئی۔", "destination_selected" to "منزل منتخب: {place}", "destination_compass" to "منزل منتخب ہو گئی · کمپاس اب اسی سمت اشارہ کرے گا۔", "place_not_found" to "جگہ نہیں ملی۔ نام چیک کریں یا انٹرنیٹ آن کریں۔", "online_search_unavailable" to "آن لائن تلاش دستیاب نہیں۔ انٹرنیٹ چیک کریں یا آف لائن جگہ منتخب کریں۔", "offline_place_selected" to "آف لائن جگہ منتخب: {place}", "place_saved" to "جگہ اس فون میں محفوظ ہو گئی۔", "place_save_failed" to "جگہ محفوظ نہیں ہو سکی۔", "destination_label" to "منزل:", "gps_source_good" to "{source} اچھا · درستگی تقریباً ±{accuracy} میٹر", "gps_source_medium" to "{source} درمیانہ · درستگی تقریباً ±{accuracy} میٹر", "gps_source_weak" to "{source} کمزور · درستگی تقریباً ±{accuracy} میٹر", "clock_design" to "گھڑی کا ڈیزائن اور تصویر", "clock_studio_title" to "3D گھڑی اسٹوڈیو", "theme_gold" to "گولڈ", "theme_silver" to "سلور", "theme_neon" to "نیون", "theme_classic" to "کلاسک", "theme_midnight" to "مڈنائٹ", "theme_sport" to "اسپورٹ", "clock_design_note" to "تصویر، گھڑی کی قسم اور تھیم ایک ساتھ محفوظ کریں۔", "photo_edit_lock" to "تصویر کی تدوین مکمل · لاک کریں", "photo_edit_unlock" to "تصویر کی جگہ / زوم بدلیں", "photo_edit_active" to "ایڈٹ موڈ فعال ہے: تصویر کو کھسکائیں یا دو انگلیوں سے زوم کریں۔ مکمل ہونے پر لاک کریں۔", "photo_locked" to "تصویر لاک ہے۔ عام استعمال میں یہ حرکت نہیں کرے گی۔", "reset_photo" to "تصویر کا زوم / جگہ ری سیٹ کریں", "no_photo" to "ابھی کوئی تصویر منتخب نہیں کی گئی", "pick_photo" to "گیلری سے تصویر منتخب کرکے محفوظ کریں", "change_photo" to "تصویر بدلیں اور محفوظ کریں", "delete_photo" to "تصویر حذف کریں", "photo_saved" to "تصویر Calendar Watch & Translator میں محفوظ ہوگئی۔", "photo_save_failed" to "تصویر محفوظ نہیں ہوسکی۔ دوسری تصویر آزمائیں۔", "photo_deleted" to "محفوظ تصویر حذف کردی گئی۔", "apply_wallpaper" to "منتخب 3D گھڑی کو Live Wallpaper بنائیں", "check_wallpaper" to "وال پیپر کی حالت دیکھیں", "disable_wallpaper" to "فعال گھڑی کا وال پیپر بند کریں", "wallpaper_active" to "حالت: Calendar Watch & Translator گھڑی کا وال پیپر فعال ہے۔", "wallpaper_inactive" to "حالت: Calendar Watch & Translator گھڑی کا وال پیپر فعال نہیں ہے۔", "wallpaper_disabled" to "Live Wallpaper بند کردیا گیا۔", "wallpaper_disable_failed" to "وال پیپر بند نہیں ہوا۔ Android Wallpaper ترتیبات میں Default wallpaper منتخب کریں۔", "current_time_speak" to "موجودہ وقت سنائیں", "chime_off" to "ہر گھنٹے وقت سنانے کا اختیار بند ہے۔", "chime_permission" to "ہر گھنٹے وقت سنانے کے لیے اگلی اسکرین پر درست الارم کی اجازت دیں۔", "chime_enabled" to "ہر گھنٹے وقت سنانے کی سہولت فعال ہے۔", "chime_disabled" to "ہر گھنٹے وقت سنانے کا اختیار بند ہے۔", "wallpaper_open_failed" to "اس ڈیوائس پر Live Wallpaper ترتیبات نہیں کھل سکیں۔", "wallpaper_check_active" to "Calendar Watch & Translator گھڑی کا وال پیپر فعال ہے۔", "wallpaper_check_inactive" to "Calendar Watch & Translator گھڑی کا وال پیپر فعال نہیں ہے۔", "analog" to "اینالاگ", "digital" to "ڈیجیٹل", "hourly_announce" to "ہر گھنٹے وقت سنائیں", "photo_dial_note" to "آپ کی منتخب تصویر 3D گھڑی کے پیچھے پورے وال پیپر پر نظر آئے گی۔", "photo_gesture_note" to "دو انگلیوں سے زوم کریں اور ایک انگلی سے تصویر سرکائیں · ", "clock_face_note" to "ہر تھیم میں 1–12 ہندسے، تین سوئیاں، ڈیجیٹل وقت اور تاریخ دکھائی دے گی۔", "live_wallpaper_note" to "Live Wallpaper ہوم اسکرین پر چلتا ہے۔ فون مکمل بند ہونے پر گھڑی نہیں چلتی؛ لاک اسکرین پر دکھائی دینا ڈیوائس کی معاونت پر منحصر ہے۔", "scientific_note" to "سائنسی کیلکولیٹر: جمع، تفریق، ضرب، تقسیم، پاور، بریکٹس، فیصد، مربع جذر، sin، cos اور tan (ڈگری)۔ ہسٹری اسی ڈیوائس پر محفوظ ہوتی ہے۔", "conversation_title" to "براہ راست گفتگو", "conversation_subtitle" to "اپنی زبان میں بولیں · دوسری زبان میں ترجمہ سنیں", "conversation_mode" to "گفتگو", "single_mode" to "صرف ترجمہ", "swap" to "زبانیں تبدیل کریں", "translation_direction" to "ترجمے کی سمت", "translate_send" to "ترجمہ کرکے بھیجیں", "offline_translation_note" to "ماڈل ڈاؤن لوڈ ہونے کے بعد معاون زبانوں کے جوڑے آف لائن ترجمہ کر سکتے ہیں۔ Speech recognition اور آواز ڈیوائس پر منحصر ہیں۔ Nepali اس ML Kit فہرست میں شامل نہیں۔", "translation_other_side" to "ترجمہ · دوسری زبان")
    )
    return translations[language]?.get(key) ?: runtimeUiTranslations["$language:$key"] ?: translations["en"]?.get(key) ?: key
}

class MainActivity : ComponentActivity() {
    private var speaker: TextToSpeech? = null
    private var adsInitialized by mutableStateOf(false)
    private var privacyOptionsRequired by mutableStateOf(false)
    private var adsInitializationStarted = false
    private var cachedAppOpenAd: AppOpenAd? = null
    private var appOpenAdLoadedAtMs = 0L
    private var appOpenAdLoading = false
    private var hasEnteredBackground = false
    private var isShowingAppOpenAd = false
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Apply the saved app locale before the first Compose frame so every
        // Locale.getDefault()-based date, number and language lookup is consistent.
        val savedLanguage = getSharedPreferences("smarttools_settings", MODE_PRIVATE)
            .getString("app_language", "en") ?: "en"
        Locale.setDefault(Locale.forLanguageTag(savedLanguage))
        speaker = TextToSpeech(this) { }
        setContent {
            SmartToolsApp(
                adsReady = adsInitialized,
                privacyOptionsRequired = privacyOptionsRequired,
                onShowPrivacyOptions = {
                    UserMessagingPlatform.showPrivacyOptionsForm(this@MainActivity) { }
                },
                onSpeak = { spokenText ->
                val selectedLanguage = getSharedPreferences("smarttools_settings", MODE_PRIVATE)
                    .getString("app_language", "en") ?: "en"
                speaker?.setLanguage(Locale.forLanguageTag(selectedLanguage))
                speaker?.speak(spokenText, TextToSpeech.QUEUE_FLUSH, null, "smarttools-clock")
            })
        }
        // Refresh consent at every launch. Ads are requested only when UMP allows it.
        val consentInformation = UserMessagingPlatform.getConsentInformation(this)
        consentInformation.requestConsentInfoUpdate(
            this,
            ConsentRequestParameters.Builder().build(),
            {
                UserMessagingPlatform.loadAndShowConsentFormIfRequired(this) {
                    privacyOptionsRequired =
                        consentInformation.privacyOptionsRequirementStatus ==
                            ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
                    val canRequest = consentInformation.canRequestAds()
                    Log.i("CalendarAds", "Consent form completed; canRequestAds=$canRequest")
                    if (canRequest) initializeAdsAfterConsent()
                    else Log.w("CalendarAds", "Ads not initialized: UMP consent does not currently allow ad requests")
                }
            },
            { error ->
                privacyOptionsRequired =
                    consentInformation.privacyOptionsRequirementStatus ==
                        ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
                val canRequest = consentInformation.canRequestAds()
                Log.e("CalendarAds", "Consent info update failed: ${error.message}; canRequestAds=$canRequest")
                if (canRequest) initializeAdsAfterConsent()
                else Log.w("CalendarAds", "Ads not initialized after consent update failure")
            }
        )
        // UMP may already have valid consent cached from a previous launch.
        // Google recommends checking immediately after requestConsentInfoUpdate()
        // as well as after the current-session consent form callback.
        val canRequestImmediately = consentInformation.canRequestAds()
        Log.i("CalendarAds", "Immediate post-update consent check; canRequestAds=$canRequestImmediately")
        if (canRequestImmediately) initializeAdsAfterConsent()
    }

    private fun initializeAdsAfterConsent() {
        if (adsInitializationStarted) return
        adsInitializationStarted = true
        Log.i("CalendarAds", "Initializing Google Mobile Ads SDK")
        MobileAds.initialize(this@MainActivity) {
            runOnUiThread {
                adsInitialized = true
                Log.i("CalendarAds", "Google Mobile Ads SDK initialization completed; ad requests enabled")
                // Preload App Open for a later foreground return. Do not interrupt
                // the user's first cold start after the home screen is already visible.
                loadAppOpenAdForLaunch()
            }
        }
    }

    private fun loadAppOpenAdForLaunch() {
        if (appOpenAdLoading || cachedAppOpenAd != null || isFinishing || isDestroyed) return
        appOpenAdLoading = true
        AppOpenAd.load(
            this,
            CALENDAR_APP_OPEN_AD_UNIT_ID,
            AdRequest.Builder().build(),
            object : AppOpenAd.AppOpenAdLoadCallback() {
                override fun onAdLoaded(ad: AppOpenAd) {
                    appOpenAdLoading = false
                    if (isFinishing || isDestroyed) return
                    cachedAppOpenAd = ad
                    appOpenAdLoadedAtMs = SystemClock.elapsedRealtime()
                    Log.i("CalendarAds", "App open ad loaded and cached")
                }
                override fun onAdFailedToLoad(error: LoadAdError) {
                    appOpenAdLoading = false
                    Log.e("CalendarAds", "App open ad failed: code=${error.code}, domain=${error.domain}, message=${error.message}")
                }
            }
        )
    }

    private fun showAppOpenAdIfAvailable() {
        if (isShowingAppOpenAd || isFinishing || isDestroyed) return
        val ad = cachedAppOpenAd
        if (ad == null) {
            loadAppOpenAdForLaunch()
            return
        }
        // Google App Open ads expire after four hours.
        if (SystemClock.elapsedRealtime() - appOpenAdLoadedAtMs >= 4 * 60 * 60 * 1000L) {
            cachedAppOpenAd = null
            loadAppOpenAdForLaunch()
            return
        }
        cachedAppOpenAd = null
        isShowingAppOpenAd = true
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdShowedFullScreenContent() {
                Log.i("CalendarAds", "App open ad shown")
            }
            override fun onAdDismissedFullScreenContent() {
                Log.i("CalendarAds", "App open ad dismissed")
                isShowingAppOpenAd = false
                loadAppOpenAdForLaunch()
            }
            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                Log.e("CalendarAds", "App open ad failed to show: ${error.message}")
                isShowingAppOpenAd = false
                loadAppOpenAdForLaunch()
            }
        }
        ad.show(this)
    }

    override fun onStart() {
        super.onStart()
        // App Open ads are shown only on a later foreground return, not on
        // the initial cold start or while the user is already using a tool.
        if (hasEnteredBackground && adsInitialized && !isShowingAppOpenAd) {
            showAppOpenAdIfAvailable()
        }
    }

    override fun onStop() {
        hasEnteredBackground = true
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        ensureHourlyChimeScheduled(this)
        rescheduleCalendarReminders(this)
    }
    override fun onDestroy() {
        speaker?.stop()
        speaker?.shutdown()
        super.onDestroy()
    }
}

@Composable
fun SmartToolsApp(
    adsReady: Boolean,
    privacyOptionsRequired: Boolean,
    onShowPrivacyOptions: () -> Unit,
    onSpeak: (String) -> Unit
) {
    val context = LocalContext.current
    val navigationPrefs = remember {
        context.getSharedPreferences("smarttools_navigation", android.content.Context.MODE_PRIVATE)
    }
    var tab by rememberSaveable {
        mutableIntStateOf(navigationPrefs.getInt("last_tab", 0).coerceIn(0, 4))
    }
    var interstitialAd by remember { mutableStateOf<InterstitialAd?>(null) }
    var interstitialLoading by remember { mutableStateOf(false) }
    // Count foreground use only; background time is excluded.
    // First interstitial is due after 30 seconds, then every 5 minutes.
    var foregroundUseMs by remember { mutableLongStateOf(0L) }
    var nextInterstitialDueAt by remember { mutableLongStateOf(30_000L) }
    var previousTab by remember { mutableIntStateOf(tab) }
    var homeTransitionPending by remember { mutableStateOf(false) }
    LaunchedEffect(tab) {
        val returnedHomeFromFeature = previousTab != 0 && tab == 0
        previousTab = tab
        // Interstitials are eligible only at a natural feature-to-home transition.
        // Never pop one while the user is idle on Home or actively using a tool.
        homeTransitionPending = returnedHomeFromFeature && foregroundUseMs >= nextInterstitialDueAt
    }
    val adActivity = context as? Activity
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(adActivity, adsReady) {
        if (adsReady && adActivity != null && !interstitialLoading && interstitialAd == null) {
            interstitialLoading = true
            loadCalendarInterstitial(adActivity) {
                interstitialAd = it
                interstitialLoading = false
            }
        }
    }
    LaunchedEffect(lifecycleOwner, adsReady, tab, adActivity) {
        if (!adsReady || adActivity == null) return@LaunchedEffect
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            var lastTick = SystemClock.elapsedRealtime()
            while (true) {
                val now = SystemClock.elapsedRealtime()
                foregroundUseMs += (now - lastTick).coerceAtLeast(0L)
                lastTick = now
                // Defer the interstitial until Home; never cover an active feature.
                if (tab == 0 && homeTransitionPending && foregroundUseMs >= nextInterstitialDueAt) {
                    homeTransitionPending = false
                    val readyAd = interstitialAd
                    if (readyAd != null) {
                        interstitialAd = null
                        nextInterstitialDueAt = foregroundUseMs + 5 * 60 * 1000L
                        readyAd.fullScreenContentCallback = object : FullScreenContentCallback() {
                            override fun onAdDismissedFullScreenContent() {
                                if (!interstitialLoading) {
                                    interstitialLoading = true
                                    loadCalendarInterstitial(adActivity) {
                                        interstitialAd = it
                                        interstitialLoading = false
                                    }
                                }
                            }
                            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                                nextInterstitialDueAt = foregroundUseMs + 60_000L
                                if (!interstitialLoading) {
                                    interstitialLoading = true
                                    loadCalendarInterstitial(adActivity) {
                                        interstitialAd = it
                                        interstitialLoading = false
                                    }
                                }
                            }
                        }
                        readyAd.show(adActivity)
                    } else if (!interstitialLoading) {
                        interstitialLoading = true
                        loadCalendarInterstitial(adActivity) {
                            interstitialAd = it
                            interstitialLoading = false
                        }
                    }
                }
                delay(1_000L)
            }
        }
    }
    // Each feature opens at its own top; do not inherit another tab scroll offset.
    val featureScrollState = remember(tab) { androidx.compose.foundation.ScrollState(0) }
    var tabHistory by rememberSaveable {
        mutableStateOf(navigationPrefs.getString("tab_history", "") ?: "")
    }
    var settingsOpen by rememberSaveable { mutableStateOf(false) }
    var toolsSelection by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(tab, tabHistory) {
        navigationPrefs.edit()
            .putInt("last_tab", tab)
            .putString("tab_history", tabHistory)
            .apply()
    }
    fun goBackOneTab() {
        val stack = tabHistory.split(",")
            .mapNotNull { it.toIntOrNull()?.takeIf { index -> index in 0..4 } }
        if (stack.isNotEmpty()) {
            tab = stack.last()
            tabHistory = stack.dropLast(1).joinToString(",")
        } else {
            tab = 0
            tabHistory = ""
        }
    }
    fun navigateToTab(nextTab: Int) {
        if (nextTab !in 0..4 || nextTab == tab) return
        val validHistory = tabHistory.split(",")
            .mapNotNull { it.toIntOrNull()?.takeIf { index -> index in 0..4 } }
        tabHistory = (validHistory + tab).takeLast(20).joinToString(",")
        tab = nextTab
    }
    var selectedCountryCode by remember {
        mutableStateOf(context.getSharedPreferences("smarttools_settings", android.content.Context.MODE_PRIVATE)
            .getString("selected_country", Locale.getDefault().country.takeIf { it in Locale.getISOCountries() } ?: "NP") ?: "NP")
    }
    var appLanguage by remember {
        mutableStateOf(context.getSharedPreferences("smarttools_settings", android.content.Context.MODE_PRIVATE)
            .getString("app_language", countryDefaultLanguage(selectedCountryCode)) ?: countryDefaultLanguage(selectedCountryCode))
    }
    var selectedTimeZoneId by remember {
        mutableStateOf(context.getSharedPreferences("smarttools_settings", android.content.Context.MODE_PRIVATE)
            .getString("selected_timezone", countryTimeZoneId(selectedCountryCode)) ?: countryTimeZoneId(selectedCountryCode))
    }
    var appFontScale by remember {
        mutableFloatStateOf(context.getSharedPreferences("smarttools_settings", android.content.Context.MODE_PRIVATE).getFloat("font_scale", 1f).coerceIn(0.85f, 1.3f))
    }
    val density = LocalDensity.current
    LaunchedEffect(appLanguage) {
        Locale.setDefault(Locale.forLanguageTag(appLanguage))
        runtimeUiTranslations.clear()
        if (appLanguage in setOf("en", "hi", "ne", "bn", "ur")) return@LaunchedEffect
        val targetCode = when (appLanguage) {
            "he" -> "iw"
            "id" -> "in"
            else -> appLanguage
        }
        if (targetCode !in TranslateLanguage.getAllLanguages()) return@LaunchedEffect
        val translator = Translation.getClient(
            TranslatorOptions.Builder()
                .setSourceLanguage(TranslateLanguage.ENGLISH)
                .setTargetLanguage(targetCode)
                .build()
        )
        try {
            // Keep model downloads on Wi-Fi; once installed, UI translations run locally.
            translator.downloadModelIfNeeded(
                DownloadConditions.Builder().requireWifi().build()
            ).awaitSmartTools()
            val cache = context.getSharedPreferences(
                "smarttools_ui_translation_$appLanguage",
                android.content.Context.MODE_PRIVATE
            )
            val pendingCache = cache.edit()
            for (key in uiTranslationKeys) {
                val cached = cache.getString(key, null)
                if (!cached.isNullOrBlank()) {
                    runtimeUiTranslations["$appLanguage:$key"] = cached
                    continue
                }
                val source = appText(key, "en")
                if (source.isNotBlank() && source != key) {
                    try {
                        val translated = translator.translate(source).awaitSmartTools()
                        runtimeUiTranslations["$appLanguage:$key"] = translated
                        pendingCache.putString(key, translated)
                    } catch (_: Exception) {
                        // A single unsupported string should not stop the rest of the UI pack.
                    }
                }
            }
            pendingCache.apply()
        } catch (_: Exception) {
            // Keep the English fallback visible if the model cannot be downloaded.
        } finally {
            translator.close()
        }
    }
    val layoutDirection = if (appLanguage == "ur" || appLanguage == "ar" || appLanguage == "fa" || appLanguage == "he") LayoutDirection.Rtl else LayoutDirection.Ltr
    CompositionLocalProvider(
        LocalDensity provides androidx.compose.ui.unit.Density(density.density, density.fontScale * appFontScale),
        LocalLayoutDirection provides layoutDirection
    ) {
    MaterialTheme(colorScheme = darkColorScheme(
        primary = Accent, background = Ink, surface = Panel,
        onPrimary = Ink, onBackground = Color.White, onSurface = Color.White
    )) {
        BackHandler(enabled = settingsOpen || tab != 0 || tabHistory.isNotBlank()) {
            if (settingsOpen) settingsOpen = false else goBackOneTab()
        }
        Scaffold(
            containerColor = Ink,
            bottomBar = {
                Column {
                    // Keep the adaptive banner in its own reserved area above the
                    // navigation dock so it can never overlap or cover a feature button.
                    // One reserved adaptive banner slot on every screen.
                    // Scaffold includes this height in its insets, keeping all
                    // feature controls clear of the ad.
                    if (adsReady) {
                        // Keep a fixed, visibly separated banner slot; do not crowd
                        // the app's custom navigation controls or scrolling content.
                        Divider(color = Color(0xFF34435F), thickness = 1.dp)
                        CalendarWatchBannerAd()
                        Spacer(Modifier.height(8.dp))
                    }
                    if (tab == 0) {
                        val dockLabels = if (appLanguage == "hi")
                            listOf("कैलेंडर", "कैलकुलेटर", "कम्पास", "अनुवादक", "मुद्रा")
                        else listOf("Calendar", "Calculator", "Compass", "Translator", "Currency")
                        val dockIcons = listOf(Icons.Default.CalendarMonth, Icons.Default.Calculate, Icons.Default.Explore, Icons.Default.Translate, Icons.Default.CurrencyExchange)
                        val dockActions = listOf(
                            { navigateToTab(1) },
                            { navigateToTab(2) },
                            { toolsSelection = 0; navigateToTab(4) },
                            { toolsSelection = 2; navigateToTab(4) },
                            { toolsSelection = 1; navigateToTab(4) }
                        )
                        NavigationBar(
                            containerColor = Color(0xFF170D12),
                            contentColor = Color(0xFFFFD27A),
                            tonalElevation = 12.dp
                        ) {
                            dockLabels.forEachIndexed { index, label ->
                                NavigationBarItem(
                                    selected = false,
                                    onClick = dockActions[index],
                                    icon = { Icon(dockIcons[index], contentDescription = label, modifier = Modifier.size(27.dp)) },
                                    label = { Text(label, maxLines = 1, fontSize = 10.sp, fontWeight = FontWeight.Bold) },
                                    alwaysShowLabel = true,
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = Color(0xFFFFE5A3),
                                        selectedTextColor = Color(0xFFFFE5A3),
                                        unselectedIconColor = Color(0xFFD7B77B),
                                        unselectedTextColor = Color(0xFFD7B77B),
                                        indicatorColor = Color(0xFF4B291F)
                                    )
                                )
                            }
                        }
                    }
                }
            }
        ) { padding ->
            Column(Modifier.fillMaxWidth().then(if (tab == 2) Modifier else Modifier.verticalScroll(featureScrollState)).padding(padding).imePadding().background(Ink).padding(horizontal = if (tab == 0) 10.dp else 8.dp, vertical = if (tab == 0) 2.dp else 4.dp)) {
                if (tab == 0) {
                    Row(
                        modifier = Modifier.fillMaxWidth().height(26.dp),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { settingsOpen = true }) {
                            Icon(Icons.Default.Settings, contentDescription = appText("settings", appLanguage), tint = Color(0xFFFFC66B), modifier = Modifier.size(26.dp))
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth().height(40.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        IconButton(onClick = { goBackOneTab() }) {
                            Icon(Icons.Default.ArrowBack, contentDescription = appText("ui_back", appLanguage), tint = Color(0xFFFFC66B), modifier = Modifier.size(28.dp))
                        }
                        Text("Calendar Watch & Translator", color = Color(0xFFFFD27A), fontSize = 18.sp, fontWeight = FontWeight.Black, letterSpacing = 1.1.sp)
                        IconButton(onClick = { settingsOpen = true }) {
                            Icon(Icons.Default.Settings, contentDescription = appText("settings", appLanguage), tint = Color(0xFFFFC66B), modifier = Modifier.size(27.dp))
                        }
                    }
                }
                if (tab != 0) Spacer(Modifier.height(4.dp))
                when (tab) {
                    0 -> SmartToolsHomeScreen(
                        language = appLanguage,
                        onOpenClock = { navigateToTab(3) },
                        onOpenCalendar = { navigateToTab(1) },
                        onOpenCalculator = { navigateToTab(2) },
                        onOpenCompass = { toolsSelection = 0; navigateToTab(4) },
                        onOpenTranslator = { toolsSelection = 2; navigateToTab(4) },
                        onOpenCurrency = { toolsSelection = 1; navigateToTab(4) }
                    )
                    1 -> FeatureScreenFrame { CalendarScreen(appLanguage, selectedCountryCode, selectedTimeZoneId) }
                    2 -> FeatureScreenFrame { CalculatorScreen(appLanguage) }
                    3 -> ClockScreen(onSpeak, appLanguage, selectedCountryCode, selectedTimeZoneId, adsReady = adsReady, onTimeZoneChange = { zone ->
                        selectedTimeZoneId = zone
                        context.getSharedPreferences("smarttools_settings", android.content.Context.MODE_PRIVATE)
                            .edit().putString("selected_timezone", zone).apply()
                        ensureHourlyChimeScheduled(context)
                    })
                    else -> FeatureScreenFrame { ToolsScreen(appLanguage, toolsSelection, selectedCountryCode) }
                }
            }
        }
        if (settingsOpen) {
            SettingsDialog(
                language = appLanguage,
                selectedCountryCode = selectedCountryCode,
                selectedTimeZoneId = selectedTimeZoneId,
                onTimeZoneChange = { zone ->
                    selectedTimeZoneId = zone
                    context.getSharedPreferences("smarttools_settings", android.content.Context.MODE_PRIVATE)
                        .edit().putString("selected_timezone", zone).apply()
                    ensureHourlyChimeScheduled(context)
                },
                onCountryChange = { code ->
                    selectedCountryCode = code
                    selectedTimeZoneId = countryTimeZoneId(code)
                    val nextLanguage = countryDefaultLanguage(code)
                    appLanguage = nextLanguage
                    context.getSharedPreferences("smarttools_settings", android.content.Context.MODE_PRIVATE)
                        .edit().putString("selected_country", code).putString("selected_timezone", countryTimeZoneId(code)).putString("app_language", nextLanguage)
                        .putString("calendar_language", nextLanguage).apply()
                    context.getSharedPreferences("smarttools_settings", android.content.Context.MODE_PRIVATE)
                        .edit().putString("calendar_system", countryDefaultCalendarSystem(code)).apply()
                    Locale.setDefault(Locale.forLanguageTag(nextLanguage))
                    ensureHourlyChimeScheduled(context)
                },
                fontScale = appFontScale,
                onLanguageChange = { code ->
                    appLanguage = code
                    context.getSharedPreferences("smarttools_settings", android.content.Context.MODE_PRIVATE)
                        .edit().putString("app_language", code).putString("calendar_language", code).apply()
                    Locale.setDefault(Locale.forLanguageTag(code))
                },
                onFontScaleChange = { scale ->
                    appFontScale = scale
                    context.getSharedPreferences("smarttools_settings", android.content.Context.MODE_PRIVATE)
                        .edit().putFloat("font_scale", scale).apply()
                },
                privacyOptionsRequired = privacyOptionsRequired,
                onShowPrivacyOptions = onShowPrivacyOptions,
                onDismiss = { settingsOpen = false }
            )
        }
    }
    }
}

@Composable
private fun SmartToolsHomeScreen(
    language: String,
    onOpenClock: () -> Unit,
    onOpenCalendar: () -> Unit,
    onOpenCalculator: () -> Unit,
    onOpenCompass: () -> Unit,
    onOpenTranslator: () -> Unit,
    onOpenCurrency: () -> Unit
) {
    val watchSpec = remember { ClockModelCatalog.models.first() }
    val watchLabel = if (language == "hi") "3D स्मार्ट घड़ी" else "3D Smart Clock"
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        // Reference-inspired clock stage: luminous mechanical clock above a richly colored panel.
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF241417)),
            elevation = CardDefaults.cardElevation(defaultElevation = 18.dp)
        ) {
            Column(
                modifier = Modifier
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xFF342020), Color(0xFF21171B), Color(0xFF120E14))
                        )
                    )
                    .border(
                        2.dp,
                        Brush.linearGradient(listOf(Color(0xFFFFE8AE), Color(0xFF9E573C), Color(0xFFFFD27A))),
                        RoundedCornerShape(22.dp)
                    )
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    watchLabel,
                    color = Color(0xFFFFD989),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(94.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    Color(0xFF806044), Color(0xFF42303A),
                                    Color(0xFF252333), Color(0xFF101018)
                                )
                            )
                        )
                        .clickable(onClick = onOpenClock),
                    contentAlignment = Alignment.Center
                ) {
                    MechanicalClock3DPreview(
                        spec = watchSpec,
                        modifier = Modifier.fillMaxSize().padding(5.dp)
                    )
                    Text(
                        if (language == "hi") "घड़ी बदलने के लिए टैप करें" else "Tap to customize",
                        color = Color(0xFFFFE2A0),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 2.dp)
                    )
                }
            }
        }

        // The live two-way interpreter is part of the home screen, not hidden behind another tab.
        TranslatorCard(language, compact = false)
    }
}

@Composable
private fun CalendarWatchBannerAd() {
    AndroidView(
        modifier = Modifier.fillMaxWidth().wrapContentHeight(),
        factory = { viewContext ->
            val metrics = viewContext.resources.displayMetrics
            val widthDp = (metrics.widthPixels / metrics.density).toInt().coerceAtLeast(320)
            val retryHandler = Handler(Looper.getMainLooper())
            var retryCount = 0
            var retryRunnable: Runnable? = null
            AdView(viewContext).apply {
                adUnitId = CALENDAR_BANNER_AD_UNIT_ID
                setAdSize(AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(viewContext, widthDp))
                adListener = object : com.google.android.gms.ads.AdListener() {
                    override fun onAdLoaded() {
                        retryCount = 0
                        retryRunnable?.let(retryHandler::removeCallbacks)
                        retryRunnable = null
                        Log.i("CalendarAds", "Banner loaded; responseInfo=$responseInfo")
                    }
                    override fun onAdFailedToLoad(error: LoadAdError) {
                        Log.e("CalendarAds", "Banner failed: code=${error.code}, domain=${error.domain}, message=${error.message}, responseInfo=${error.responseInfo}")
                        // Retry transient no-fill/network failures with bounded backoff.
                        // Never create a second AdView or overlap app controls.
                        if (retryCount < 8) {
                            retryCount += 1
                            val delayMs = (15_000L * retryCount).coerceAtMost(120_000L)
                            retryRunnable?.let(retryHandler::removeCallbacks)
                            retryRunnable = Runnable {
                                Log.i("CalendarAds", "Retrying banner request #$retryCount")
                                loadAd(AdRequest.Builder().build())
                            }.also { retryHandler.postDelayed(it, delayMs) }
                        } else {
                            Log.w("CalendarAds", "Banner retry limit reached; waiting for next app view recreation")
                        }
                    }
                }
                Log.i("CalendarAds", "Requesting adaptive banner ad; widthDp=$widthDp, unit=$adUnitId")
                loadAd(AdRequest.Builder().build())
            }
        },
        onRelease = {
            it.adListener = object : AdListener() {}
            it.destroy()
        }
    )
}

@Composable
private fun FeatureScreenFrame(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 760.dp)
            .shadow(16.dp, RoundedCornerShape(26.dp), clip = false)
            .clip(RoundedCornerShape(26.dp))
            .background(
                Brush.linearGradient(
                    listOf(
                        Color(0xFFFFE7A0),
                        Color(0xFFB8792C),
                        Color(0xFF4B2A18),
                        Color(0xFF21120D)
                    )
                )
            )
            .border(1.dp, Color(0xFFFFD77B), RoundedCornerShape(26.dp))
            .padding(2.dp)
            .background(Color(0xFF1B1010), RoundedCornerShape(24.dp))
            .padding(2.dp)
    ) {
        content()
    }
}

@Composable
private fun HomeToolCard(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .height(122.dp)
            .shadow(18.dp, RoundedCornerShape(24.dp), clip = false)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF2B1B0C)),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.linearGradient(
                        listOf(Color(0xFF6B4A1F), Color(0xFF38230E), Color(0xFF160E07))
                    )
                )
                .border(1.dp, Color(0xFFE0B85B).copy(alpha = 0.92f), RoundedCornerShape(24.dp))
                .padding(vertical = 12.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(66.dp)
                    .shadow(8.dp, RoundedCornerShape(22.dp), clip = false)
                    .clip(RoundedCornerShape(22.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xFFFFF0A8), Color(0xFFE5B94F), Color(0xFF9C6418))
                        )
                    )
                    .border(1.dp, Color(0xFFFFE9A6).copy(alpha = 0.95f), RoundedCornerShape(22.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = label, tint = Color(0xFF39220A), modifier = Modifier.size(38.dp))
            }
            Spacer(Modifier.height(8.dp))
            Text(
                label,
                color = Color(0xFFFFE6A0),
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun SettingsDialog(
    language: String,
    selectedCountryCode: String,
    selectedTimeZoneId: String,
    onTimeZoneChange: (String) -> Unit,
    onCountryChange: (String) -> Unit,
    fontScale: Float,
    onLanguageChange: (String) -> Unit,
    onFontScaleChange: (Float) -> Unit,
    privacyOptionsRequired: Boolean,
    onShowPrivacyOptions: () -> Unit,
    onDismiss: () -> Unit
) {
    val settingsContext = LocalContext.current
    val settingsPrefs = remember(settingsContext) {
        settingsContext.getSharedPreferences("smarttools_settings", android.content.Context.MODE_PRIVATE)
    }
    var languageMenu by remember { mutableStateOf(false) }
    var languageSearch by remember { mutableStateOf("") }
    var timeZoneMenu by remember { mutableStateOf(false) }
    var firstDayMenu by remember { mutableStateOf(false) }
    var calendarTypeMenu by remember { mutableStateOf(false) }
    var resetRegionalSettingsDialog by remember { mutableStateOf(false) }
    var defaultCalendarType by remember { mutableStateOf(settingsPrefs.getString("calendar_system", "auto") ?: "auto") }
    var firstDaySetting by remember { mutableStateOf(settingsPrefs.getString("calendar_first_day", "auto") ?: "auto") }
    var showAlternateCalendar by remember { mutableStateOf(settingsPrefs.getBoolean("calendar_show_alternate", true)) }
    var showHolidayMarkers by remember { mutableStateOf(settingsPrefs.getBoolean("calendar_show_holiday_markers", true)) }
    var showSeconds by remember { mutableStateOf(settingsPrefs.getBoolean("clock_show_seconds", true)) }
    var use24HourClock by remember { mutableStateOf(settingsPrefs.getBoolean("clock_24_hour", false)) }
    val clockPrefs = remember(settingsContext) {
        settingsContext.getSharedPreferences("smarttools_clock", android.content.Context.MODE_PRIVATE)
    }
    var hourlyChimeEnabled by remember { mutableStateOf(clockPrefs.getBoolean("hourly_chime", false)) }
    var chimeSettingsStatus by remember { mutableStateOf("") }
    val reminderStore = remember(settingsContext) { CalendarReminderStore(settingsContext) }
    var reminderCount by remember { mutableIntStateOf(reminderStore.getAll().size) }
    var clearRemindersDialog by remember { mutableStateOf(false) }
    var privacyExpanded by remember { mutableStateOf(true) }
    var aboutExpanded by remember { mutableStateOf(false) }
    // Show every ISO country with its flag and the language selected for that country.
    // Language names are always displayed in English, never in native scripts.
    val countries = remember {
        val preferredLanguages = mapOf(
            "NP" to "ne", "IN" to "hi", "CN" to "zh", "TW" to "zh", "HK" to "zh",
            "JP" to "ja", "KR" to "ko", "US" to "en", "GB" to "en", "CA" to "en",
            "AU" to "en", "NZ" to "en", "FR" to "fr", "DE" to "de", "ES" to "es",
            "MX" to "es", "BR" to "pt", "PT" to "pt", "RU" to "ru", "BD" to "bn",
            "PK" to "ur", "SA" to "ar", "AE" to "ar", "ID" to "id", "TR" to "tr",
            "IT" to "it", "NL" to "nl", "TH" to "th", "VN" to "vi", "IR" to "fa"
        )
        val availableByCountry = Locale.getAvailableLocales()
            .filter { it.country in Locale.getISOCountries() && it.language.isNotBlank() && it.language != "und" }
            .groupBy { it.country }
        Locale.getISOCountries().map { countryCode ->
            val countryName = Locale("", countryCode).getDisplayCountry(Locale.ENGLISH).ifBlank { countryCode }
            val languageCode = preferredLanguages[countryCode]
                ?: countryDefaultLanguage(countryCode)
            val languageName = Locale.forLanguageTag(languageCode).getDisplayLanguage(Locale.ENGLISH).ifBlank { languageCode }
            Triple(countryCode, countryName, languageCode to languageName)
        }.sortedBy { it.second.lowercase(Locale.ROOT) }
    }
    fun flagEmoji(countryCode: String): String = countryCode.uppercase(Locale.ROOT)
        .take(2).map { char -> String(Character.toChars(0x1F1E6 + (char.code - 'A'.code))) }.joinToString("")
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.ArrowBack, contentDescription = appText("ui_back", language), tint = Accent)
                }
                Icon(Icons.Default.Settings, contentDescription = null, tint = Accent)
                Spacer(Modifier.width(8.dp))
                Text(appText("settings", language), color = Accent, fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(
                Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Default.Language, contentDescription = null, tint = Accent)
                    Text(when (language) { "hi" -> "देश और भाषा"; "ne" -> "देश र भाषा"; "bn" -> "দেশ ও ভাষা"; "ur" -> "ملک اور زبان"; else -> "Country & language" }, color = Color.White, fontWeight = FontWeight.SemiBold)
                }
                OutlinedButton(onClick = { languageMenu = true }, modifier = Modifier.fillMaxWidth()) {
                    val selectedLocale = Locale.forLanguageTag(language)
                    val selectedOption = countries.firstOrNull { it.first == selectedCountryCode }
                    Text((selectedOption?.let { flagEmoji(it.first) + "  " } ?: "🌐  ") +
                        (selectedOption?.second ?: Locale.forLanguageTag(language).getDisplayLanguage(Locale.ENGLISH).ifBlank { selectedLocale.language }) + " · " + Locale.forLanguageTag(language).getDisplayLanguage(Locale.ENGLISH))
                    Spacer(Modifier.weight(1f))
                    Icon(Icons.Default.Search, contentDescription = null)
                }
                if (languageMenu) {
                    AlertDialog(
                        onDismissRequest = { languageMenu = false; languageSearch = "" },
                        title = { Text(appText("ui_choose_language", language), color = Accent) },
                        text = {
                            Column(Modifier.heightIn(max = 420.dp)) {
                                OutlinedTextField(
                                    value = languageSearch,
                                    onValueChange = { languageSearch = it },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true,
                                    label = { Text(appText("ui_search_languages", language)) },
                                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) }
                                )
                                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                                    countries.filter { (countryCode, countryName, languageInfo) ->
                                        languageSearch.isBlank() ||
                                            countryName.contains(languageSearch, ignoreCase = true) ||
                                            languageInfo.second.contains(languageSearch, ignoreCase = true) ||
                                            countryCode.contains(languageSearch, ignoreCase = true) ||
                                            languageInfo.first.contains(languageSearch, ignoreCase = true)
                                    }.forEach { (countryCode, countryName, languageInfo) ->
                                        DropdownMenuItem(
                                            text = {
                                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                                    Text(flagEmoji(countryCode), fontSize = 20.sp)
                                                    Column {
                                                        Text(countryName, color = Color.White)
                                                        Text(languageInfo.second, color = Muted, fontSize = 11.sp)
                                                    }
                                                }
                                            },
                                            onClick = {
                                                onCountryChange(countryCode)
                                                if (languageInfo.first != language) onLanguageChange(languageInfo.first)
                                                languageMenu = false
                                                languageSearch = ""
                                            }
                                        )
                                    }
                                }
                            }
                        },
                        confirmButton = {
                            TextButton(onClick = { languageMenu = false; languageSearch = "" }) { Text(appText("ui_close", language)) }
                        }
                    )
                }
                Text(
                    when {
                        language in setOf("en", "hi", "ne", "bn", "ur") ->
                            "Full app interface translation is available for this language."
                        language in TranslateLanguage.getAllLanguages() || (language == "he" && "iw" in TranslateLanguage.getAllLanguages()) || (language == "id" && "in" in TranslateLanguage.getAllLanguages()) ->
                            "On-device UI translation pack downloads over Wi-Fi. Labels appear as each translation is ready."
                        else ->
                            "This language is selectable, but an on-device translation model is not available. Untranslated text stays in English."
                    },
                    color = Muted,
                    fontSize = 11.sp,
                    lineHeight = 15.sp
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Default.FormatSize, contentDescription = null, tint = Accent)
                    Text("${appText("text_size", language)} · ${(fontScale * 100).toInt()}%", color = Color.White, fontWeight = FontWeight.SemiBold)
                }
                Slider(value = fontScale, onValueChange = onFontScaleChange, valueRange = 0.85f..1.3f)

                Divider(color = Color(0xFF34435F))
                Text(if (language == "hi") "क्षेत्रीय सेटिंग्स" else "Regional settings", color = Accent, fontWeight = FontWeight.Bold)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Public, contentDescription = null, tint = Accent)
                    Spacer(Modifier.width(8.dp))
                    Text(if (language == "hi") "देश का समय क्षेत्र" else "Country time zone", color = Color.White, modifier = Modifier.weight(1f))
                    Box {
                        TextButton(onClick = { timeZoneMenu = true }) {
                            Text(selectedTimeZoneId.substringAfterLast('/').replace('_', ' '), color = Accent, maxLines = 1)
                        }
                        DropdownMenu(expanded = timeZoneMenu, onDismissRequest = { timeZoneMenu = false }) {
                            countryTimeZoneChoices(selectedCountryCode).forEach { zone ->
                                DropdownMenuItem(
                                    text = { Text(zone.replace('_', ' ')) },
                                    onClick = { onTimeZoneChange(zone); timeZoneMenu = false }
                                )
                            }
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(if (language == "hi") "डिफ़ॉल्ट कैलेंडर प्रणाली" else "Default calendar system", color = Color.White, modifier = Modifier.weight(1f))
                    Box {
                        TextButton(onClick = { calendarTypeMenu = true }) {
                            Text(when (defaultCalendarType) {
                                "islamic" -> "Islamic (Hijri)"
                                "islamic-civil" -> "Islamic Civil"
                                "islamic-umalqura" -> "Umm al-Qura"
                                "hebrew" -> "Hebrew"
                                "chinese" -> "Chinese"
                                "buddhist" -> "Buddhist"
                                "indian" -> "Indian National"
                                "japanese" -> "Japanese"
                                "persian" -> "Persian"
                                "roc" -> "Minguo (ROC)"
                                "coptic" -> "Coptic"
                                "ethiopic" -> "Ethiopic"
                                else -> if (language == "hi") "देश के अनुसार" else "Country default"
                            }, color = Accent)
                        }
                        DropdownMenu(expanded = calendarTypeMenu, onDismissRequest = { calendarTypeMenu = false }) {
                            listOf(
                                "auto" to if (language == "hi") "देश के अनुसार" else "Country default",
                                "islamic" to "Islamic (Hijri)",
                                "islamic-civil" to "Islamic Civil",
                                "islamic-umalqura" to "Islamic Umm al-Qura",
                                "hebrew" to "Hebrew",
                                "chinese" to "Chinese",
                                "buddhist" to "Buddhist",
                                "indian" to "Indian National",
                                "japanese" to "Japanese",
                                "persian" to "Persian",
                                "roc" to "Minguo (ROC)",
                                "coptic" to "Coptic",
                                "ethiopic" to "Ethiopic"
                            ).forEach { (key, label) ->
                                DropdownMenuItem(text = { Text(label) }, onClick = {
                                    defaultCalendarType = key
                                    settingsPrefs.edit().putString("calendar_system", key).apply()
                                    calendarTypeMenu = false
                                })
                            }
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(if (language == "hi") "सप्ताह का पहला दिन" else "First day of week", color = Color.White, modifier = Modifier.weight(1f))
                    Box {
                        TextButton(onClick = { firstDayMenu = true }) {
                            Text(when (firstDaySetting) {
                                "sunday" -> if (language == "hi") "रविवार" else "Sunday"
                                "monday" -> if (language == "hi") "सोमवार" else "Monday"
                                else -> if (language == "hi") "देश के अनुसार" else "Country default"
                            }, color = Accent)
                        }
                        DropdownMenu(expanded = firstDayMenu, onDismissRequest = { firstDayMenu = false }) {
                            listOf("auto" to if (language == "hi") "देश के अनुसार" else "Country default",
                                "sunday" to if (language == "hi") "रविवार" else "Sunday",
                                "monday" to if (language == "hi") "सोमवार" else "Monday").forEach { (key, label) ->
                                DropdownMenuItem(text = { Text(label) }, onClick = {
                                    firstDaySetting = key
                                    settingsPrefs.edit().putString("calendar_first_day", key).apply()
                                    firstDayMenu = false
                                })
                            }
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(if (language == "hi") "वैकल्पिक कैलेंडर तारीख दिखाएँ" else "Show alternate calendar dates", color = Color.White, modifier = Modifier.weight(1f))
                    Switch(checked = showAlternateCalendar, onCheckedChange = {
                        showAlternateCalendar = it
                        settingsPrefs.edit().putBoolean("calendar_show_alternate", it).apply()
                    })
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(if (language == "hi") "छुट्टी के निशान दिखाएँ" else "Show public-holiday markers", color = Color.White, modifier = Modifier.weight(1f))
                    Switch(checked = showHolidayMarkers, onCheckedChange = {
                        showHolidayMarkers = it
                        settingsPrefs.edit().putBoolean("calendar_show_holiday_markers", it).apply()
                    })
                }
                Divider(color = Color(0xFF34435F))
                Text(if (language == "hi") "सूचनाएँ और अलर्ट" else "Notifications & alerts", color = Accent, fontWeight = FontWeight.Bold)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(if (language == "hi") "हर घंटे समय सुनाएँ" else "Announce time every hour", color = Color.White)
                        Text(chimeSettingsStatus.ifBlank {
                            if (hourlyChimeEnabled) {
                                if (language == "hi") "हर घंटे अलार्म चालू है" else "Hourly alarm is enabled"
                            } else if (language == "hi") "अभी बंद है" else "Currently off"
                        }, color = Muted, fontSize = 11.sp)
                    }
                    Switch(checked = hourlyChimeEnabled, onCheckedChange = { enabled ->
                        val alarmManager = settingsContext.getSystemService(android.content.Context.ALARM_SERVICE) as android.app.AlarmManager
                        val pendingIntent = android.app.PendingIntent.getBroadcast(
                            settingsContext, 7301, Intent(settingsContext, HourlyChimeReceiver::class.java),
                            android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE
                        )
                        if (!enabled) {
                            alarmManager.cancel(pendingIntent)
                            clockPrefs.edit().putBoolean("hourly_chime", false).apply()
                            hourlyChimeEnabled = false
                            chimeSettingsStatus = if (language == "hi") "घंटे का अलार्म बंद है" else "Hourly alarm disabled"
                        } else if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S &&
                            !alarmManager.canScheduleExactAlarms()) {
                            chimeSettingsStatus = if (language == "hi") "अगली स्क्रीन पर सटीक अलार्म अनुमति दें" else "Allow exact alarms on the next screen"
                            runCatching {
                                settingsContext.startActivity(Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                                    data = android.net.Uri.parse("package:" + settingsContext.packageName)
                                })
                            }
                        } else {
                            val zone = runCatching { java.time.ZoneId.of(selectedTimeZoneId) }.getOrDefault(java.time.ZoneId.systemDefault())
                            val nextHour = java.time.ZonedDateTime.now(zone).withMinute(0).withSecond(0).withNano(0).plusHours(1)
                            alarmManager.setExactAndAllowWhileIdle(
                                android.app.AlarmManager.RTC_WAKEUP,
                                nextHour.toInstant().toEpochMilli(),
                                pendingIntent
                            )
                            clockPrefs.edit().putBoolean("hourly_chime", true).apply()
                            hourlyChimeEnabled = true
                            chimeSettingsStatus = if (language == "hi") "हर घंटे अलार्म चालू है" else "Hourly alarm enabled"
                        }
                    })
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(if (language == "hi") "कैलेंडर रिमाइंडर" else "Calendar reminders", color = Color.White)
                        Text(if (language == "hi") "$reminderCount सेव रिमाइंडर" else "$reminderCount saved reminders", color = Muted, fontSize = 11.sp)
                    }
                    TextButton(onClick = { clearRemindersDialog = true }, enabled = reminderCount > 0) {
                        Text(if (language == "hi") "सभी हटाएँ" else "Clear all", color = if (reminderCount > 0) Accent else Muted)
                    }
                }
                if (clearRemindersDialog) {
                    AlertDialog(
                        onDismissRequest = { clearRemindersDialog = false },
                        title = { Text(if (language == "hi") "सभी रिमाइंडर हटाएँ?" else "Clear all reminders?") },
                        text = { Text(if (language == "hi") "सभी सेव कैलेंडर रिमाइंडर हटेंगे और उनके लंबित अलार्म रद्द होंगे।" else "All saved calendar reminders will be deleted and their pending alarms cancelled.") },
                        confirmButton = {
                            TextButton(onClick = {
                                reminderStore.deleteAll()
                                reminderCount = 0
                                clearRemindersDialog = false
                            }) { Text(if (language == "hi") "हटाएँ" else "Clear all") }
                        },
                        dismissButton = {
                            TextButton(onClick = { clearRemindersDialog = false }) { Text(if (language == "hi") "रद्द करें" else "Cancel") }
                        }
                    )
                }
                OutlinedButton(onClick = {
                    val intent = Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(
                        android.provider.Settings.EXTRA_APP_PACKAGE, settingsContext.packageName
                    )
                    runCatching { settingsContext.startActivity(intent) }.onFailure {
                        settingsContext.startActivity(Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            android.net.Uri.parse("package:" + settingsContext.packageName)))
                    }
                }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.Notifications, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (language == "hi") "Android नोटिफिकेशन सेटिंग खोलें" else "Open Android notification settings")
                }
                OutlinedButton(onClick = {
                    settingsContext.startActivity(Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        android.net.Uri.parse("package:" + settingsContext.packageName)))
                }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.Settings, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (language == "hi") "ऐप अनुमति और स्टोरेज सेटिंग" else "App permissions & storage settings")
                }
                Divider(color = Color(0xFF34435F))
                Text(if (language == "hi") "घड़ी सेटिंग्स" else "Clock settings", color = Accent, fontWeight = FontWeight.Bold)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(if (language == "hi") "24 घंटे का समय" else "24-hour time", color = Color.White, modifier = Modifier.weight(1f))
                    Switch(checked = use24HourClock, onCheckedChange = {
                        use24HourClock = it
                        settingsPrefs.edit().putBoolean("clock_24_hour", it).apply()
                    })
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(if (language == "hi") "सेकंड दिखाएँ" else "Show seconds", color = Color.White, modifier = Modifier.weight(1f))
                    Switch(checked = showSeconds, onCheckedChange = {
                        showSeconds = it
                        settingsPrefs.edit().putBoolean("clock_show_seconds", it).apply()
                    })
                }
                Divider(color = Color(0xFF34435F))
                OutlinedButton(onClick = { resetRegionalSettingsDialog = true }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.Restore, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (language == "hi") "क्षेत्रीय और घड़ी सेटिंग रीसेट करें" else "Reset regional and clock settings")
                }
                if (resetRegionalSettingsDialog) {
                    AlertDialog(
                        onDismissRequest = { resetRegionalSettingsDialog = false },
                        title = { Text(if (language == "hi") "सेटिंग रीसेट करें?" else "Reset settings?") },
                        text = { Text(if (language == "hi") "कैलेंडर प्रणाली, सप्ताह का पहला दिन और घड़ी विकल्प डिफ़ॉल्ट पर लौटेंगे। देश, भाषा और आपकी सेव की गई सामग्री नहीं हटेगी।" else "Calendar system, week start and clock options will return to defaults. Your country, language and saved content will not be deleted.") },
                        confirmButton = {
                            TextButton(onClick = {
                                settingsPrefs.edit()
                                    .putString("calendar_system", "auto")
                                    .putString("calendar_first_day", "auto")
                                    .putBoolean("calendar_show_alternate", true)
                                    .putBoolean("calendar_show_holiday_markers", true)
                                    .putBoolean("clock_24_hour", false)
                                    .putBoolean("clock_show_seconds", true)
                                    .apply()
                                val alarmManager = settingsContext.getSystemService(android.content.Context.ALARM_SERVICE) as android.app.AlarmManager
                                val chimeIntent = android.app.PendingIntent.getBroadcast(
                                    settingsContext, 7301, Intent(settingsContext, HourlyChimeReceiver::class.java),
                                    android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE
                                )
                                alarmManager.cancel(chimeIntent)
                                clockPrefs.edit().putBoolean("hourly_chime", false).apply()
                                hourlyChimeEnabled = false
                                defaultCalendarType = "auto"
                                firstDaySetting = "auto"
                                showAlternateCalendar = true
                                showHolidayMarkers = true
                                use24HourClock = false
                                showSeconds = true
                                resetRegionalSettingsDialog = false
                            }) { Text(if (language == "hi") "रीसेट करें" else "Reset", color = Accent) }
                        },
                        dismissButton = {
                            TextButton(onClick = { resetRegionalSettingsDialog = false }) {
                                Text(if (language == "hi") "रद्द करें" else "Cancel")
                            }
                        },
                        containerColor = Panel,
                        titleContentColor = Color.White,
                        textContentColor = Color.White
                    )
                }
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { privacyExpanded = !privacyExpanded }.padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Security, contentDescription = null, tint = Accent)
                    Spacer(Modifier.width(10.dp))
                    Text(if (language == "hi") "गोपनीयता नीति (Privacy Policy)" else if (language == "ne") "गोपनीयता नीति (Privacy Policy)" else "Privacy Policy", color = Color.White, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    Icon(if (privacyExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore, contentDescription = null, tint = Muted)
                }
                if (privacyExpanded) {
                    val context = LocalContext.current
                    val privacyCopy = when (language) {
                        "hi" -> "• लोकेशन केवल दिशा और दूरी दिखाने के लिए उपयोग होती है।\\n• फोटो, सेव जगहें, रिमाइंडर और कैलकुलेटर हिस्ट्री फोन में लोकल रहती हैं।\\n• मुद्रा दर, ऑनलाइन जगह खोज और छुट्टियों के लिए इंटरनेट कनेक्शन चाहिए।\\n• ऐप की अनुमति आप Android सेटिंग में कभी भी बदल सकते हैं।"
                        "ne" -> "• स्थान अनुमति दिशा र दूरीका लागि मात्र प्रयोग हुन्छ।\\n• फोटो, सुरक्षित स्थान, रिमाइन्डर र हिस्ट्री फोनमै रहन्छन्।\\n• मुद्रा दर, अनलाइन खोज र बिदाका लागि इन्टरनेट चाहिन्छ।"
                        "bn" -> "• অবস্থান শুধু দিক ও দূরত্ব দেখাতে ব্যবহৃত হয়।\\n• ছবি, সংরক্ষিত স্থান, রিমাইন্ডার ও হিস্ট্রি ফোনেই থাকে।\\n• মুদ্রার হার ও অনলাইন অনুসন্ধানে ইন্টারনেট লাগে।"
                        "ur" -> "• مقام صرف سمت اور فاصلے کے لیے استعمال ہوتا ہے۔\\n• تصاویر، محفوظ مقامات، یاددہانیاں اور ہسٹری فون میں رہتی ہیں۔\\n• کرنسی ریٹ اور آن لائن تلاش کے لیے انٹرنیٹ درکار ہے۔"
                        else -> "• Location is used for direction and distance when you use Direction Finder.\\n• Photos, saved places, reminders and calculator history are stored locally on this phone.\\n• Currency rates, online place search and holiday data need internet access.\\n• You can review or change app permissions in Android settings."
                    }
                    Text(privacyCopy, color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
                    val advertisingCopy = when (language) {
                        "hi" -> "विज्ञापन और डेटा: इस ऐप में Google Mobile Ads (AdMob) के बैनर, इंटरस्टिशियल, रिवॉर्डेड और ऐप-ओपन विज्ञापन इस्तेमाल होते हैं। विज्ञापन दिखाने और धोखाधड़ी रोकने के लिए Google आपके डिवाइस/ऐप से जुड़ी जानकारी, विज्ञापन पहचानकर्ता, IP पता और विज्ञापन अनुरोध/डायग्नोस्टिक्स प्रोसेस कर सकता है। जहाँ कानून के अनुसार ज़रूरी हो, विज्ञापन अनुरोध से पहले Google का सहमति संदेश दिखाया जाता है। आप उपलब्ध होने पर नीचे ‘विज्ञापन गोपनीयता विकल्प’ से अपनी पसंद बदल सकते हैं। विज्ञापन की उपलब्धता, प्रकार और आवृत्ति Google AdMob की मंज़ूरी, सहमति, नेटवर्क और विज्ञापन इन्वेंटरी पर निर्भर करती है; विज्ञापन दिखने की गारंटी नहीं है।"
                        "ne" -> "विज्ञापन र डेटा: यस एपमा Google Mobile Ads (AdMob) का ब्यानर, इन्टरस्टिसियल, रिवार्डेड र एप-ओपन विज्ञापन प्रयोग हुन्छन्। विज्ञापन देखाउन र दुरुपयोग रोक्न Google ले डिभाइस/एपसम्बन्धी जानकारी, विज्ञापन पहिचानकर्ता, IP ठेगाना तथा विज्ञापन अनुरोध/डायग्नोस्टिक्स प्रशोधन गर्न सक्छ। कानुनले आवश्यक पारेमा विज्ञापन अनुरोधअघि Google को सहमति सन्देश देखाइन्छ। उपलब्ध हुँदा ‘विज्ञापन गोपनीयता विकल्प’ बाट आफ्नो छनोट बदल्न सक्नुहुन्छ। विज्ञापन देखिने/नदेखिने कुरा Google AdMob को स्थिति, सहमति, नेटवर्क र उपलब्ध विज्ञापनमा निर्भर हुन्छ।"
                        else -> "Advertising and data: This app uses Google Mobile Ads (AdMob) for banner, interstitial, rewarded and app-open ads. To deliver ads and prevent fraud, Google may process device/app information, the advertising ID, IP address, and ad request/diagnostic data. Where required by law, Google's consent message is presented before ad requests. When available, you can change your choices using Ad privacy options below. Ad availability, format and frequency depend on AdMob account/app status, consent, network connectivity and available inventory; an ad display is not guaranteed."
                    }
                    Text(advertisingCopy, color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
                    val adRulesCopy = when (language) {
                        "hi" -> "AdMob विज्ञापन के नियम: (1) अपने विज्ञापन पर खुद क्लिक न करें और किसी से क्लिक करवाने को न कहें। (2) नकली/बार-बार क्लिक, बॉट, खरीदा हुआ या संदिग्ध ट्रैफ़िक मना है। (3) विज्ञापन को ऐप के बटन, नेविगेशन या कंटेंट जैसा न दिखाएँ; विज्ञापन और ऐप के कंट्रोल साफ़ अलग रहें। (4) विज्ञापन किसी बटन को ढकें नहीं और गलती से क्लिक होने की जगह पर न हों। (5) विज्ञापन देखने या क्लिक करने के बदले इनाम/पैसा न दें। Rewarded विज्ञापन केवल साफ़ बताए गए वैकल्पिक लाभ के लिए हो सकता है। (6) विज्ञापन उपलब्ध न होना, सीमित होना या सहमति के कारण न दिखना संभव है। (7) Google की Publisher Policies, AdMob Policies, गोपनीयता और बच्चों/दर्शक-वर्ग के नियम लागू होते हैं।"
                        "ne" -> "AdMob विज्ञापन नियमहरू: (1) आफ्नै विज्ञापनमा क्लिक नगर्नुहोस् र अरूलाई क्लिक गर्न नभन्नुहोस्। (2) नक्कली/बारम्बार क्लिक, बोट, किनेको वा शंकास्पद ट्राफिक निषेध छ। (3) विज्ञापनलाई एपका बटन, नेभिगेसन वा सामग्रीजस्तो नदेखाउनुहोस्; विज्ञापन र एपका नियन्त्रण स्पष्ट छुट्टै हुनुपर्छ। (4) विज्ञापनले बटन छोप्नु वा गल्तीले क्लिक हुने ठाउँमा हुनु हुँदैन। (5) विज्ञापन हेर्न वा क्लिक गर्नको बदलामा पैसा/इनाम नदिनुहोस्। Rewarded विज्ञापन स्पष्ट रूपमा बताइएको वैकल्पिक सुविधाका लागि मात्र हो। (6) सहमति, नेटवर्क वा विज्ञापन उपलब्धताका कारण विज्ञापन नदेखिन सक्छ। (7) Google Publisher Policies, AdMob Policies, गोपनीयता र बाल-दर्शकसम्बन्धी नियम लागू हुन्छन्।"
                        else -> "AdMob rules: (1) Never click your own ads or ask anyone to click them. (2) Fake/repeated clicks, bots, purchased or suspicious traffic are prohibited. (3) Never make ads look like app buttons, navigation or app content; keep ads clearly separate from controls. (4) Ads must not cover controls or be placed where accidental taps are likely. (5) Never pay or reward users for clicking or viewing ads. Rewarded ads may offer only a clearly disclosed optional in-app benefit. (6) Ads may be limited or unavailable because of consent, network or inventory. (7) Google Publisher Policies, AdMob policies, privacy rules and child/audience requirements apply."
                    }
                    Text(adRulesCopy, color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
                    val privacyContactCopy = when (language) {
                        "hi" -> "ऐप डेवलपर: RKD AI Films\\nगोपनीयता संपर्क: rkdaifilms@gmail.com"
                        "ne" -> "एप विकासकर्ता: RKD AI Films\\nगोपनीयता सम्पर्क: rkdaifilms@gmail.com"
                        else -> "App developer: RKD AI Films\\nPrivacy contact: rkdaifilms@gmail.com"
                    }
                    Text(privacyContactCopy, color = Color.White, fontSize = 12.sp, lineHeight = 18.sp)
                    OutlinedButton(
                        onClick = {
                            val policyUri = Uri.parse("https://github.com/rkdaifilms/SmartTools/blob/main/PRIVACY_POLICY.md")
                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, policyUri)) }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(when (language) {
                            "hi" -> "पूरी गोपनीयता नीति पढ़ें"
                            "ne" -> "पूरा गोपनीयता नीति पढ्नुहोस्"
                            else -> "Read full Privacy Policy"
                        })
                    }
                    if (privacyOptionsRequired) {
                        OutlinedButton(
                            onClick = onShowPrivacyOptions,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(if (language == "hi") "विज्ञापन गोपनीयता विकल्प" else "Ad privacy options")
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            val intent = Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
                            runCatching { context.startActivity(intent) }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Security, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(when (language) {
                            "hi" -> "ऐप की अनुमतियाँ खोलें"
                            "ne" -> "एपका अनुमति व्यवस्थापन"
                            "bn" -> "অ্যাপের অনুমতি পরিচালনা করুন"
                            "ur" -> "ایپ کی اجازتیں منظم کریں"
                            else -> "Manage app permissions"
                        })
                    }
                }
                Divider(color = Color(0xFF34435F))
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { aboutExpanded = !aboutExpanded }.padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Info, contentDescription = null, tint = Accent)
                    Spacer(Modifier.width(10.dp))
                    Text(appText("about", language), color = Color.White, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    Icon(if (aboutExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore, contentDescription = null, tint = Muted)
                }
                if (aboutExpanded) {
                    val context = LocalContext.current
                    val versionName = runCatching {
                        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "1.0"
                    }.getOrDefault("1.0")
                    val aboutCopy = when (language) {
                        "hi" -> "Calendar Watch & Translator एक ऑल-इन-वन उपयोगिता ऐप है। इसमें कैलेंडर, रिमाइंडर, जन्मदिन, वैज्ञानिक कैलकुलेटर, स्मार्ट घड़ी, लाइव वॉलपेपर घड़ी, विश्व समय, दिशा खोजक, मुद्रा कन्वर्टर और वॉइस ट्रांसलेटर शामिल हैं।\\n\\nकुछ सुविधाएँ ऑफलाइन चलती हैं; ऑनलाइन खोज और मुद्रा दरों के लिए इंटरनेट चाहिए।\\n\\nसंस्करण $versionName"
                        "ne" -> "Calendar Watch & Translator मा पात्रो, रिमाइन्डर, क्यालकुलेटर, स्मार्ट घडी, विश्व समय, दिशा खोजक, मुद्रा रूपान्तरण र आवाज अनुवाद समावेश छन्।\\n\\nसंस्करण $versionName"
                        "bn" -> "Calendar Watch & Translator-এ ক্যালেন্ডার, রিমাইন্ডার, জন্মদিন, বৈজ্ঞানিক ক্যালকুলেটর, স্মার্ট ঘড়ি, লাইভ ওয়ালপেপার ঘড়ি, বিশ্ব সময়, দিকনির্দেশক, মুদ্রা রূপান্তরক এবং ভয়েস অনুবাদ রয়েছে।\\n\\nঅফলাইন সুবিধাগুলো ইন্টারনেট ছাড়াই চলে। অনলাইন অনুসন্ধান ও মুদ্রার হারের জন্য ইন্টারনেট প্রয়োজন।\\n\\nসংস্করণ $versionName"
                        "ur" -> "Calendar Watch & Translator میں کیلنڈر، یاددہانیاں، سالگرہ، سائنسی کیلکولیٹر، اسمارٹ گھڑی، لائیو وال پیپر گھڑی، عالمی وقت، سمت تلاش کرنے والا، کرنسی کنورٹر اور صوتی ترجمہ شامل ہیں۔\\n\\nآف لائن سہولیات انٹرنیٹ کے بغیر کام کرتی ہیں۔ آن لائن تلاش اور کرنسی ریٹس کے لیے انٹرنیٹ درکار ہے۔\\n\\nورژن $versionName"
                        else -> "Calendar Watch & Translator brings together a calendar, reminders, birthdays, scientific calculator, smart clock, live clock wallpaper, global time zones, direction finder, currency converter and voice translator.\\n\\nOffline tools work without a connection. Online search and currency rates require internet.\\n\\nVersion $versionName"
                    }
                    Text(aboutCopy, color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Icon(Icons.Default.Check, contentDescription = null, tint = Accent)
                Spacer(Modifier.width(6.dp))
                Text(appText("done", language), color = Accent)
            }
        },
        containerColor = Panel,
        titleContentColor = Color.White,
        textContentColor = Color.White
    )
}

@Composable
private fun SmartToolsHeroBanner() {
    val shape = RoundedCornerShape(24.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(12.dp, shape, clip = false)
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFF243D68), Color(0xFF101B32), Color(0xFF392B25))
                ),
                shape
            )
            .border(1.dp, Color(0xFFFFC76A), shape)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    "Calendar Watch & Translator",
                    color = Accent,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.4.sp,
                    maxLines = 1
                )
                Text(
                    "Your daily tools,\none simple place",
                    color = Color.White,
                    fontSize = 19.sp,
                    lineHeight = 22.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "Calendar • Clock • Calculator • Compass • Translator",
                    color = Color(0xFFD5DFEF),
                    fontSize = 10.sp,
                    lineHeight = 14.sp
                )
                Text(
                    "FAST  •  SIMPLE  •  OFFLINE READY",
                    color = Accent,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Column(
                modifier = Modifier.weight(0.82f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HeroFeatureIcon(Icons.Default.CalendarMonth, Modifier.weight(1f), "Calendar")
                    HeroFeatureIcon(Icons.Default.AccessTime, Modifier.weight(1f), "Clock")
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HeroFeatureIcon(Icons.Default.Calculate, Modifier.weight(1f), "Calculator")
                    HeroFeatureIcon(Icons.Default.Explore, Modifier.weight(1f), "Compass")
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HeroFeatureIcon(Icons.Default.Translate, Modifier.weight(1f), "Translator")
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun HeroFeatureIcon(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier,
    label: String
) {
    Column(
        modifier = modifier
            .background(Color(0xFF0D1729).copy(alpha = 0.78f), RoundedCornerShape(14.dp))
            .border(1.dp, Color(0xFF8C744F), RoundedCornerShape(14.dp))
            .padding(vertical = 8.dp, horizontal = 3.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(icon, contentDescription = label, tint = Accent, modifier = Modifier.size(25.dp))
        Text(label, color = Color.White, fontSize = 9.sp, maxLines = 1)
    }
}

private data class HolidayCountry(val code: String, val name: String, val holidayDataAvailable: Boolean = false)
private val fallbackHolidayCountries = Locale.getISOCountries().mapNotNull { code ->
    val countryName = Locale("", code).getDisplayCountry(Locale.ENGLISH)
    countryName.takeIf { it.isNotBlank() }?.let { HolidayCountry(code, it) }
}.sortedBy { it.name }
private val countryHolidayCache = mutableMapOf<String, Map<String, List<String>>>()

private suspend fun fetchAvailableHolidayCountries(): List<HolidayCountry> = withContext(Dispatchers.IO) {
    val connection = URL("https://date.nager.at/api/v3/AvailableCountries").openConnection() as HttpURLConnection
    try {
        connection.requestMethod = "GET"
        connection.connectTimeout = 10000
        connection.readTimeout = 10000
        if (connection.responseCode !in 200..299) throw IllegalStateException("Country list unavailable")
        val array = org.json.JSONArray(connection.inputStream.bufferedReader().use { it.readText() })
        (0 until array.length()).mapNotNull { index ->
            val item = array.getJSONObject(index)
            val code = item.optString("countryCode")
            val name = item.optString("name")
            if (code.length == 2 && name.isNotBlank()) HolidayCountry(code, name) else null
        }.sortedBy { it.name }
    } finally { connection.disconnect() }
}

private class HolidayDataUnavailableException : Exception("Holiday data is not available for this country or year")

private suspend fun fetchCountryHolidays(
    year: Int,
    countryCode: String,
    language: String,
    preferences: android.content.SharedPreferences
): Map<String, List<String>> = withContext(Dispatchers.IO) {
    val normalizedCountry = countryCode.lowercase(Locale.ROOT)
    val normalizedLanguage = language.lowercase(Locale.ROOT)
    val cacheKey = normalizedCountry + "-" + year + "-" + normalizedLanguage
    val memoryCache = synchronized(countryHolidayCache) { countryHolidayCache[cacheKey] }
    if (memoryCache != null) return@withContext memoryCache

    val preferenceKey = "holiday_cache_v2_" + cacheKey
    val savedCache = runCatching {
        val raw = preferences.getString(preferenceKey, null) ?: return@runCatching emptyMap()
        val json = org.json.JSONObject(raw)
        val restored = mutableMapOf<String, List<String>>()
        val keys = json.keys()
        while (keys.hasNext()) {
            val date = keys.next()
            val values = json.optJSONArray(date) ?: org.json.JSONArray()
            restored[date] = (0 until values.length()).map { values.optString(it) }
        }
        restored
    }.getOrDefault(emptyMap())

    try {
        val connection = URL("https://holiday.omikuji.dev/api/v1/country/" + normalizedCountry + ".json")
            .openConnection() as HttpURLConnection
        val result = try {
            connection.requestMethod = "GET"
            connection.connectTimeout = 12000
            connection.readTimeout = 15000
            connection.setRequestProperty("Accept", "application/json")
            if (connection.responseCode == 404) throw HolidayDataUnavailableException()
            if (connection.responseCode !in 200..299) throw IllegalStateException("Holiday service unavailable")
            val payload = org.json.JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
            val years = payload.optJSONArray("years") ?: org.json.JSONArray()
            if ((0 until years.length()).none { years.optInt(it) == year }) {
                throw HolidayDataUnavailableException()
            }
            val holidayArray = payload.optJSONArray("holidays") ?: org.json.JSONArray()
            val holidays = mutableMapOf<String, MutableList<String>>()
            val localizedKeys = when (normalizedLanguage) {
                "zh" -> listOf("zh-cn", "zh-tw")
                "iw" -> listOf("he")
                "in" -> listOf("id")
                else -> listOf(normalizedLanguage)
            }
            for (index in 0 until holidayArray.length()) {
                val item = holidayArray.optJSONObject(index) ?: continue
                val date = item.optString("date")
                if (!date.startsWith("$year-")) continue
                val names = item.optJSONObject("name")
                val localizedName = localizedKeys.firstNotNullOfOrNull { key ->
                    names?.optString(key)?.takeIf { it.isNotBlank() && it != "null" }
                }
                val localName = item.optString("local").takeIf {
                    it.isNotBlank() && it != "null"
                }
                val name = localizedName ?: localName ?: names?.optString("en")?.takeIf(String::isNotBlank)
                if (date.isBlank() || name.isNullOrBlank()) continue
                val regions = item.optJSONArray("regions")
                val scope = if (regions != null && regions.length() > 0) {
                    "Regional: " + (0 until regions.length()).joinToString(", ") { regions.optString(it) }
                } else {
                    val governmentOnly = item.optString("scope") == "government"
                    if (governmentOnly) "Government" else "National"
                }
                val status = item.optString("status").takeIf(String::isNotBlank)
                val observed = if (item.optBoolean("observed", false)) " · Observed" else ""
                val details = listOfNotNull(scope, status, observed.takeIf(String::isNotBlank))
                    .joinToString(" · ")
                holidays.getOrPut(date) { mutableListOf() }.add("$name · $details")
            }
            holidays.mapValues { it.value.distinct() }
        } finally {
            connection.disconnect()
        }
        val encoded = org.json.JSONObject().apply {
            result.forEach { (date, names) -> put(date, org.json.JSONArray(names)) }
        }
        preferences.edit().putString(preferenceKey, encoded.toString()).apply()
        synchronized(countryHolidayCache) { countryHolidayCache[cacheKey] = result }
        result
    } catch (error: Exception) {
        // Secondary feed broadens coverage if the worldwide feed has no entry
        // for a territory or has not published the requested year yet.
        val secondaryFeed = runCatching {
            val fallbackConnection = URL(
                "https://nagerholidays.com/api/v4/Holidays/" + countryCode.uppercase(Locale.ROOT) + "/" + year
            ).openConnection() as HttpURLConnection
            try {
                fallbackConnection.requestMethod = "GET"
                fallbackConnection.connectTimeout = 10000
                fallbackConnection.readTimeout = 12000
                if (fallbackConnection.responseCode !in 200..299) {
                    throw HolidayDataUnavailableException()
                }
                val array = org.json.JSONArray(
                    fallbackConnection.inputStream.bufferedReader().use { it.readText() }
                )
                val holidays = mutableMapOf<String, MutableList<String>>()
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    val date = item.optString("date")
                    val englishName = item.optString("name")
                    val localName = item.optString("localName")
                    val name = if (normalizedLanguage == "en") englishName
                        else localName.ifBlank { englishName }
                    if (!date.startsWith("$year-") || name.isBlank()) continue
                    val types = item.optJSONArray("holidayTypes") ?: item.optJSONArray("types")
                    val typeLabel = if (types != null && types.length() > 0) {
                        (0 until types.length()).joinToString(", ") { types.optString(it) }
                    } else "Public holiday"
                    val national = item.optBoolean("nationalHoliday", item.optBoolean("global", false))
                    val regions = item.optJSONArray("subdivisionCodes") ?: item.optJSONArray("counties")
                    val scope = if (national) "National" else if (regions != null && regions.length() > 0) {
                        "Regional: " + (0 until regions.length()).joinToString(", ") { regions.optString(it) }
                    } else "Regional"
                    holidays.getOrPut(date) { mutableListOf() }.add("$name · $typeLabel · $scope")
                }
                holidays.mapValues { it.value.distinct() }
            } finally {
                fallbackConnection.disconnect()
            }
        }.getOrNull()

        val finalResult = when {
            secondaryFeed != null -> secondaryFeed
            savedCache.isNotEmpty() -> savedCache
            else -> throw error
        }
        val encoded = org.json.JSONObject().apply {
            finalResult.forEach { (date, names) -> put(date, org.json.JSONArray(names)) }
        }
        preferences.edit().putString(preferenceKey, encoded.toString()).apply()
        synchronized(countryHolidayCache) { countryHolidayCache[cacheKey] = finalResult }
        finalResult
    }
}

private fun calendarStatusText(key: String, language: String, country: String = ""): String {
    val messages = mapOf(
        "en" to mapOf("loading" to "Loading country calendar…", "checking" to "Checking worldwide holiday coverage…", "loading_country" to "Loading {country} holidays…", "saved" to "Public holidays · saved on this phone", "unsupported" to "Country selectable · public holiday feed not currently supported", "offline" to "Holiday data unavailable offline. Connect to the internet and retry.", "holidays" to "Holidays", "no_feed" to "No holiday feed", "festivals" to "Festivals & Holidays", "none" to "No festivals are listed for this month."),
        "hi" to mapOf("loading" to "देश का कैलेंडर लोड हो रहा है…", "checking" to "दुनिया भर की छुट्टियों की उपलब्धता जाँची जा रही है…", "loading_country" to "{country} की छुट्टियाँ लोड हो रही हैं…", "saved" to "सार्वजनिक छुट्टियाँ · इस फोन में सेव हैं", "unsupported" to "देश चुना जा सकता है · छुट्टियों की सूची उपलब्ध नहीं", "offline" to "ऑफलाइन छुट्टियों का डेटा उपलब्ध नहीं। इंटरनेट से जुड़कर फिर कोशिश करें।", "holidays" to "छुट्टियाँ", "no_feed" to "छुट्टियों की सूची नहीं", "festivals" to "त्योहार और छुट्टियाँ", "none" to "इस महीने के लिए कोई त्योहार सूचीबद्ध नहीं है।"),
        "ne" to mapOf("loading" to "देशको पात्रो लोड हुँदैछ…", "checking" to "विश्वव्यापी बिदाको उपलब्धता जाँच हुँदैछ…", "loading_country" to "{country} का बिदाहरू लोड हुँदैछन्…", "saved" to "सार्वजनिक बिदा · यस फोनमा सुरक्षित", "unsupported" to "देश छान्न सकिन्छ · बिदा सूची उपलब्ध छैन", "offline" to "अफलाइन बिदा डेटा उपलब्ध छैन। इन्टरनेट जोडेर फेरि प्रयास गर्नुहोस्।", "holidays" to "बिदाहरू", "no_feed" to "बिदा सूची छैन", "festivals" to "चाडपर्व र बिदाहरू", "none" to "यो महिनाका लागि कुनै चाडपर्व सूचीबद्ध छैन।"),
        "bn" to mapOf("loading" to "দেশের ক্যালেন্ডার লোড হচ্ছে…", "checking" to "বিশ্বব্যাপী ছুটির তথ্য পরীক্ষা হচ্ছে…", "loading_country" to "{country} ছুটি লোড হচ্ছে…", "saved" to "সরকারি ছুটি · এই ফোনে সংরক্ষিত", "unsupported" to "দেশ নির্বাচন করা যাবে · ছুটির তালিকা নেই", "offline" to "অফলাইনে ছুটির তথ্য নেই। ইন্টারনেটে যুক্ত হয়ে আবার চেষ্টা করুন।", "holidays" to "ছুটি", "no_feed" to "ছুটির তালিকা নেই", "festivals" to "উৎসব ও ছুটি", "none" to "এই মাসের জন্য কোনো উৎসব তালিকাভুক্ত নেই।"),
        "ur" to mapOf("loading" to "ملک کا کیلنڈر لوڈ ہو رہا ہے…", "checking" to "دنیا بھر کی تعطیلات کی دستیابی دیکھی جا رہی ہے…", "loading_country" to "{country} کی تعطیلات لوڈ ہو رہی ہیں…", "saved" to "سرکاری تعطیلات · اس فون میں محفوظ", "unsupported" to "ملک منتخب کیا جا سکتا ہے · تعطیلات کی فہرست دستیاب نہیں", "offline" to "آف لائن تعطیلات کا ڈیٹا دستیاب نہیں۔ انٹرنیٹ سے جڑ کر دوبارہ کوشش کریں۔", "holidays" to "تعطیلات", "no_feed" to "تعطیلات کی فہرست نہیں", "festivals" to "تہوار اور تعطیلات", "none" to "اس مہینے کے لیے کوئی تہوار درج نہیں۔")
    )
    val template = messages[language]?.get(key) ?: messages["en"]?.get(key) ?: key
    return template.replace("{country}", country)
}

@Composable
private fun CalendarScreen(appLanguage: String, selectedCountryCode: String, selectedTimeZoneId: String) {
    val context = LocalContext.current
    val calendarPreferences = remember(context) {
        context.getSharedPreferences("smarttools_settings", android.content.Context.MODE_PRIVATE)
    }
    var monthAnchorDate by remember(selectedCountryCode, selectedTimeZoneId) { mutableStateOf(java.time.ZonedDateTime.now(java.time.ZoneId.of(selectedTimeZoneId)).toLocalDate()) }
    val countryZone = remember(selectedCountryCode, selectedTimeZoneId) { java.time.ZoneId.of(selectedTimeZoneId) }
    val today = java.time.ZonedDateTime.now(countryZone).toLocalDate()
    var selectedDate by remember { mutableStateOf(today) }
    val countryCode = selectedCountryCode
    LaunchedEffect(selectedTimeZoneId) {
        // Keep the hourly chime aligned with the app-selected regional time zone.
        ensureHourlyChimeScheduled(context)
    }
    LaunchedEffect(selectedCountryCode) {
        monthAnchorDate = java.time.ZonedDateTime.now(countryZone).toLocalDate()
        selectedDate = java.time.ZonedDateTime.now(countryZone).toLocalDate()
    }
    val calendarLocale = remember(appLanguage, countryCode) {
        runCatching {
            Locale.Builder().setLocale(Locale.forLanguageTag(appLanguage)).setRegion(countryCode).build()
        }.getOrDefault(Locale.forLanguageTag(appLanguage))
    }
    var calendarSystem by remember {
        mutableStateOf(
            calendarPreferences.getString("calendar_system", countryDefaultCalendarSystem(countryCode))
                ?: countryDefaultCalendarSystem(countryCode)
        )
    }
    DisposableEffect(calendarPreferences) {
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { prefs, key ->
            if (key == "calendar_system") {
                calendarSystem = prefs.getString("calendar_system", "auto") ?: "auto"
            }
        }
        calendarPreferences.registerOnSharedPreferenceChangeListener(listener)
        onDispose { calendarPreferences.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    var calendarSystemMenu by remember { mutableStateOf(false) }
    var countries by remember {
        mutableStateOf(Locale.getISOCountries().mapNotNull { code ->
            val name = Locale("", code).getDisplayCountry(calendarLocale)
            name.takeIf { it.isNotBlank() }?.let { HolidayCountry(code, it) }
        }.sortedBy { it.name })
    }
    var supportedHolidayCountries by remember { mutableStateOf(calendarPreferences.getStringSet("supported_holiday_countries", emptySet())?.toSet().orEmpty()) }
    var holidayDirectoryReady by remember { mutableStateOf(false) }
    var publicHolidays by remember { mutableStateOf<Map<String, List<String>>>(emptyMap()) }
    var holidayStatus by remember { mutableStateOf(calendarStatusText("loading", appLanguage)) }
    LaunchedEffect(appLanguage) {
        countries = Locale.getISOCountries().mapNotNull { code ->
            val name = Locale("", code).getDisplayCountry(calendarLocale)
            name.takeIf { it.isNotBlank() }?.let { HolidayCountry(code, it) }
        }.sortedBy { it.name }
    }
    LaunchedEffect(Unit) {
        // Country selection is based on ISO 3166, not on the holiday provider's
        // country directory. The selected country's feed is requested directly.
        supportedHolidayCountries = Locale.getISOCountries().toSet()
        holidayDirectoryReady = true
    }
    val firstDayPreference = calendarPreferences.getString("calendar_first_day", "auto") ?: "auto"
    val localeFirstDay = java.util.Calendar.getInstance(calendarLocale).firstDayOfWeek
    val firstDayValue = when (firstDayPreference) {
        "sunday" -> 7
        "monday" -> 1
        else -> if (localeFirstDay == java.util.Calendar.SUNDAY) 7 else localeFirstDay - 1
    }
    val nepaliCalendarLanguage = if (appLanguage.startsWith("ne", ignoreCase = true)) Lang.NEPALI else Lang.ENGLISH
    val calendarMonth = remember(monthAnchorDate, calendarSystem, calendarLocale, countryCode, firstDayValue, nepaliCalendarLanguage) {
        if (calendarSystem == "nepali") {
            buildNepaliCalendarMonth(monthAnchorDate, firstDayValue, nepaliCalendarLanguage)
        } else {
            buildCalendarMonth(monthAnchorDate, calendarSystem, calendarLocale, countryCode, firstDayValue)
        }
    }
    LaunchedEffect(calendarMonth) {
        if (selectedDate !in calendarMonth.dates) selectedDate = calendarMonth.firstDate
    }
    LaunchedEffect(calendarMonth.dates.map { it.year }.distinct(), countryCode, holidayDirectoryReady, appLanguage) {
        if (!holidayDirectoryReady) {
            holidayStatus = calendarStatusText("checking", appLanguage)
            return@LaunchedEffect
        }
        holidayStatus = calendarStatusText("loading_country", appLanguage, countries.firstOrNull { it.code == countryCode }?.name ?: countryCode)
        try {
            // Try the selected country's holiday endpoint directly. The provider's
            // directory can lag behind newly supported countries, so it must not
            // prevent a country such as India from being queried.
            val combined = linkedMapOf<String, List<String>>()
            calendarMonth.dates.map { it.year }.distinct().forEach { year ->
                combined.putAll(fetchCountryHolidays(year, countryCode, appLanguage, calendarPreferences))
            }
            publicHolidays = combined
            holidayStatus = if (combined.isEmpty()) calendarStatusText("none", appLanguage)
                else calendarStatusText("saved", appLanguage)
        } catch (error: Exception) {
            publicHolidays = emptyMap()
            holidayStatus = if (error is HolidayDataUnavailableException)
                calendarStatusText("unsupported", appLanguage)
            else calendarStatusText("offline", appLanguage)
        }
    }
    val showAlternateDates = calendarPreferences.getBoolean("calendar_show_alternate", true)
    val showHolidayMarkers = calendarPreferences.getBoolean("calendar_show_holiday_markers", true)
    // FeatureScreenFrame is a Box, so keep all calendar sections in one vertical root Column.
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Main month calendar is first; the holiday list is always shown beneath it.
        Text(
        if (appLanguage == "hi") "मुख्य कैलेंडर" else if (appLanguage == "ne") "मुख्य पात्रो" else "MAIN CALENDAR",
        modifier = Modifier.fillMaxWidth().padding(start = 4.dp, top = 8.dp, bottom = 4.dp),
        color = Accent,
        fontSize = 15.sp,
        fontWeight = FontWeight.ExtraBold
    )
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .wrapContentHeight()
            .pointerInput(calendarMonth.firstDate, calendarSystem) {
                var horizontalDistance = 0f
                detectHorizontalDragGestures(
                    onHorizontalDrag = { change, dragAmount ->
                        horizontalDistance += dragAmount
                        change.consume()
                    },
                    onDragEnd = {
                        if (horizontalDistance > 70f) {
                            val previous = if (calendarSystem == "nepali") shiftNepaliCalendarMonth(calendarMonth.firstDate, -1)
                                else shiftCalendarMonth(calendarMonth.firstDate, calendarSystem, calendarLocale, countryCode, -1)
                            monthAnchorDate = previous
                            selectedDate = previous
                        } else if (horizontalDistance < -70f) {
                            val next = if (calendarSystem == "nepali") shiftNepaliCalendarMonth(calendarMonth.firstDate, 1)
                                else shiftCalendarMonth(calendarMonth.firstDate, calendarSystem, calendarLocale, countryCode, 1)
                            monthAnchorDate = next
                            selectedDate = next
                        }
                        horizontalDistance = 0f
                    },
                    onDragCancel = { horizontalDistance = 0f }
                )
            },
        colors = CardDefaults.cardColors(containerColor = Panel),
        shape = RoundedCornerShape(24.dp)
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(appText("calendar_system", appLanguage), color = Muted, fontSize = 11.sp, modifier = Modifier.weight(1f))
                Box {
                    TextButton(onClick = { calendarSystemMenu = true }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)) {
                        Text(
                            when (calendarSystem) {
                                "islamic" -> "Islamic"
                                "islamic-civil" -> "Islamic Civil"
                                "islamic-umalqura" -> "Islamic Umm al-Qura"
                                "hebrew" -> "Hebrew"
                                "chinese" -> "Chinese"
                                "buddhist" -> "Buddhist"
                                "indian" -> "Indian National"
                                "japanese" -> "Japanese"
                                "persian" -> "Persian"
                                "roc" -> "Minguo (ROC)"
                                "coptic" -> "Coptic"
                                "ethiopic" -> "Ethiopic"
                                "nepali" -> "Bikram Sambat (Nepali)"
                                else -> "Country default"
                            },
                            color = Accent,
                            fontSize = 12.sp
                        )
                    }
                    DropdownMenu(expanded = calendarSystemMenu, onDismissRequest = { calendarSystemMenu = false }) {
                        listOf(
                            "auto" to "Country default",
                            "islamic" to "Islamic (Hijri)",
                            "islamic-civil" to "Islamic Civil",
                            "islamic-umalqura" to "Islamic Umm al-Qura",
                            "hebrew" to "Hebrew",
                            "chinese" to "Chinese",
                            "buddhist" to "Buddhist",
                            "indian" to "Indian National",
                            "japanese" to "Japanese",
                            "persian" to "Persian",
                            "roc" to "Minguo (ROC)",
                            "coptic" to "Coptic",
                            "ethiopic" to "Ethiopic",
                            "nepali" to "Bikram Sambat (Nepali)"
                        ).forEach { (code, label) ->
                            DropdownMenuItem(
                                text = { Text(label) },
                                onClick = {
                                    calendarSystem = code
                                    calendarPreferences.edit().putString("calendar_system", code).apply()
                                    calendarSystemMenu = false
                                }
                            )
                        }
                    }
                }
            }
            Text(
                holidayStatus,
                color = if (countryCode in supportedHolidayCountries) Color(0xFF75D69A) else Muted,
                fontSize = 10.sp,
                lineHeight = 14.sp
            )
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                IconButton(onClick = {
                    val previous = if (calendarSystem == "nepali") shiftNepaliCalendarMonth(calendarMonth.firstDate, -1)
                        else shiftCalendarMonth(calendarMonth.firstDate, calendarSystem, calendarLocale, countryCode, -1)
                    monthAnchorDate = previous
                    selectedDate = previous
                }) { Icon(Icons.Default.ChevronLeft, "Previous month", tint = Color.White) }
                Text(calendarMonth.title,
                    Modifier.weight(1f), color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                TextButton(onClick = { monthAnchorDate = today; selectedDate = today }, contentPadding = PaddingValues(horizontal = 6.dp)) { Text(appText("today", appLanguage), color = Accent) }
                IconButton(onClick = {
                    val next = if (calendarSystem == "nepali") shiftNepaliCalendarMonth(calendarMonth.firstDate, 1)
                        else shiftCalendarMonth(calendarMonth.firstDate, calendarSystem, calendarLocale, countryCode, 1)
                    monthAnchorDate = next
                    selectedDate = next
                }) { Icon(Icons.Default.ChevronRight, "Next month", tint = Color.White) }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                calendarMonth.weekdays.forEach { dayName ->
                    Text(dayName, color = Muted, modifier = Modifier.weight(1f), fontSize = 11.sp)
                }
            }
            Spacer(Modifier.height(10.dp))
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                calendarMonth.cells.chunked(7).forEach { week ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        week.forEach { cell ->
                            val gregorianDate = cell.date
                            Box(
                                Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .background(
                                        when {
                                            gregorianDate != null && gregorianDate == selectedDate -> Accent
                                            gregorianDate != null && gregorianDate == today -> Color(0xFF52627D)
                                            else -> Color.Transparent
                                        },
                                        RoundedCornerShape(12.dp)
                                    )
                                    .clickable(enabled = gregorianDate != null) {
                                        gregorianDate?.let { selectedDate = it }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                if (gregorianDate != null) {
                                    val dayNumber = cell.dayNumber ?: gregorianDate.dayOfMonth
                                    val nepaliDay = if (calendarSystem != "nepali" && countryCode == "NP" && calendarSystem == "auto") runCatching {
                                        NepaliDate.ofGregorian(gregorianDate.year, gregorianDate.monthValue, gregorianDate.dayOfMonth).dayOfMonth
                                    }.getOrNull() else null
                                    val alternateDay = remember(gregorianDate, calendarSystem, appLanguage, countryCode) {
                                        if (calendarSystem == "auto") formatAlternateCalendarDay(gregorianDate, calendarSystem, calendarLocale, countryCode) else null
                                    }
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            "$dayNumber",
                                            color = if (gregorianDate == today) Ink else Color.White,
                                            fontWeight = if (gregorianDate == today) FontWeight.Bold else FontWeight.Normal,
                                            fontSize = 13.sp
                                        )
                                        if (calendarSystem == "nepali" && cell.tithiLabel != null) {
                                            Text(
                                                cell.tithiLabel,
                                                color = if (gregorianDate == today) Ink else Color(0xFF9FE3FF),
                                                fontSize = 6.sp,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        } else if (showAlternateDates && nepaliDay != null) {
                                            Text("$nepaliDay", color = if (gregorianDate == today) Ink else Muted, fontSize = 8.sp)
                                        } else if (showAlternateDates && alternateDay != null) {
                                            Text(alternateDay, color = if (gregorianDate == today) Ink else Color(0xFF9FE3FF), fontSize = 8.sp)
                                        }
                                        if (showHolidayMarkers && (
                                            cell.isPublicHoliday ||
                                                cell.eventLabels.isNotEmpty() ||
                                                !publicHolidays[gregorianDate.toString()].isNullOrEmpty()
                                        )) {
                                            Text("•", color = Color(0xFFFF8A80), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    val selectedBs = if (countryCode == "NP") runCatching {
        NepaliDate.ofGregorian(selectedDate.year, selectedDate.monthValue, selectedDate.dayOfMonth)
    }.getOrNull() else null
    val selectedPatro = selectedBs?.let { runCatching { Patro.info(it) }.getOrNull() }
    val patroMonthEvents = remember(calendarMonth.dates, countryCode, nepaliCalendarLanguage) {
        if (countryCode != "NP") emptyList() else calendarMonth.dates.mapNotNull { date ->
            val bs = runCatching { NepaliDate.ofGregorian(date.year, date.monthValue, date.dayOfMonth) }.getOrNull()
            val info = bs?.let { runCatching { Patro.info(it) }.getOrNull() }
            val names = info?.events?.mapNotNull { it.name(nepaliCalendarLanguage).takeIf(String::isNotBlank) }.orEmpty()
            val holidayLabel = if (nepaliCalendarLanguage == Lang.NEPALI) "सार्वजनिक बिदा" else "Public holiday"
            val eventNames = (names + if (info?.isPublicHoliday == true && names.isEmpty()) listOf(holidayLabel) else emptyList()).distinct()
            eventNames.takeIf { it.isNotEmpty() }?.map { name -> Triple(date, name, "patro") }
        }.flatten()
    }
    val calendarMonthDates = remember(calendarMonth.dates) { calendarMonth.dates.toSet() }
    val monthPublicHolidays = publicHolidays.entries.flatMap { (dateText, names) ->
        val date = runCatching { LocalDate.parse(dateText) }.getOrNull()
        if (date != null && date in calendarMonthDates) names.map { name -> Triple(date, name.substringBefore(" · "), "public") } else emptyList()
    }
    val sundayItems = emptyList<Triple<LocalDate, String, String>>()
    val festivalItems = (patroMonthEvents + monthPublicHolidays + sundayItems)
        .distinctBy { it.first.toString() + "|" + it.second }
        .sortedBy { it.first }
    Text(
        if (appLanguage == "hi") "छुट्टियाँ और त्योहार (${festivalItems.size})" else if (appLanguage == "ne") "बिदा र चाडपर्व (${festivalItems.size})" else "HOLIDAYS & FESTIVALS (${festivalItems.size})",
        modifier = Modifier.fillMaxWidth().padding(start = 4.dp, top = 8.dp),
        color = Accent,
        fontSize = 14.sp,
        fontWeight = FontWeight.ExtraBold
    )
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(20.dp)) {
        Column(
            Modifier
                .fillMaxWidth()
                .heightIn(max = 360.dp)
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(calendarStatusText("festivals", appLanguage), color = Accent, fontWeight = FontWeight.Bold)
            if (festivalItems.isEmpty()) {
                Text(calendarStatusText("none", appLanguage), color = Muted, fontSize = 12.sp)
            } else {
                festivalItems.forEach { (date, name, _) ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(date.format(java.time.format.DateTimeFormatter.ofPattern("dd MMM")), color = Accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.width(62.dp))
                        Text(name, color = Color.White, fontSize = 13.sp)
                    }
                }
            }
        }
    }
    Spacer(Modifier.height(12.dp))
    Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(appText("selected_date", appLanguage), color = Accent, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
            Text(selectedDate.dayOfWeek.getDisplayName(TextStyle.FULL, calendarLocale), color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Bold)
            Text(selectedDate.format(java.time.format.DateTimeFormatter.ofPattern("dd MMMM yyyy", calendarLocale)), color = Muted)
            val alternateDate = remember(selectedDate, calendarSystem, appLanguage, countryCode) {
                formatAlternateCalendarDate(selectedDate, calendarSystem, calendarLocale, countryCode)
            }
            if (showAlternateDates && alternateDate != null) {
                Text(alternateDate, color = Color(0xFF9FE3FF), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }
            if (showHolidayMarkers) publicHolidays[selectedDate.toString()].orEmpty().forEach { Text("• " + it.substringBefore(" · "), color = Accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }
            if (selectedBs != null) {
                Text((if (nepaliCalendarLanguage == Lang.NEPALI) "विक्रम संवत: " else "Bikram Sambat: ") +
                    selectedBs.toLongString(lang = nepaliCalendarLanguage), color = Color.White, fontSize = 16.sp)
                selectedPatro?.tithi?.let { Text((if (nepaliCalendarLanguage == Lang.NEPALI) "तिथि: " else "Tithi: ") +
                    it.name(nepaliCalendarLanguage), color = Muted, fontSize = 12.sp) }
                if (selectedPatro?.isPublicHoliday == true) Text(
                    if (nepaliCalendarLanguage == Lang.NEPALI) "आज सार्वजनिक बिदा हो" else "Public holiday",
                    color = Accent, fontWeight = FontWeight.Bold)
                selectedPatro?.events?.map { it.name(nepaliCalendarLanguage) }?.take(5)?.forEach { Text("• " + it, color = Muted, fontSize = 12.sp) }
            }
        }
    }
    Spacer(Modifier.height(8.dp))
        CalendarReminderCard(selectedDate, appLanguage, selectedTimeZoneId)
        BirthdayEventsCard(appLanguage)
    }
}

@Composable
private fun CalculatorScreen(appLanguage: String) {
    var expression by remember { mutableStateOf(TextFieldValue("")) }
    var useRadians by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val prefs = remember(context) {
        context.getSharedPreferences("smarttools_calculator", android.content.Context.MODE_PRIVATE)
    }
    var memory by remember { mutableStateOf(prefs.getString("memory", "0")?.toDoubleOrNull() ?: 0.0) }
    val history = remember {
        mutableStateListOf<Pair<String, String>>().apply {
            addAll(CalculatorHistoryCodec.decode(prefs.getString("history", "") ?: ""))
        }
    }
    val liveResult = remember(expression.text, useRadians) {
        calculatorLiveResult(expression.text, useRadians)
    }
    fun saveHistory() {
        prefs.edit().putString("history", CalculatorHistoryCodec.encode(history)).apply()
    }
    fun saveMemory(value: Double) {
        if (value.isFinite()) {
            memory = value
            prefs.edit().putString("memory", value.toString()).apply()
        }
    }
    fun insertAtCursor(value: String) {
        expression = insertCalculatorText(expression, value)
    }
    fun moveCalculatorCursor(delta: Int, extendSelection: Boolean = false) {
        val current = expression.selection
        val next = (current.end + delta).coerceIn(0, expression.text.length)
        expression = expression.copy(
            selection = if (extendSelection) TextRange(current.start, next) else TextRange(next)
        )
    }
    fun calculate() {
        val entered = expression.text.trim()
        if (entered.isEmpty()) return
        val answer = calculatorLiveResult(entered, useRadians)
        if (answer == null) {
            Toast.makeText(context, "अधूरा या गलत expression", Toast.LENGTH_SHORT).show()
            return
        }
        history.add(0, entered to answer)
        while (history.size > 100) history.removeAt(history.lastIndex)
        saveHistory()
    }
    fun copyText(label: String, value: String) {
        if (value.isBlank()) return
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText(label, value))
        Toast.makeText(context, "Copied", Toast.LENGTH_SHORT).show()
    }
    val keys = listOf(
        "sin", "cos", "tan", "÷",
        "7", "8", "9", "×",
        "4", "5", "6", "−",
        "1", "2", "3", "+",
        "C", "⌫", "0", ".",
        "(", ")", "√", "^",
        "asin", "acos", "atan", "!",
        "log", "ln", "pi", "e",
        "abs", "%", "=", "exp",
        "sinh", "cosh", "tanh"
    )
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
        Text(appText("calculator", appLanguage), color = Accent, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(24.dp)) {
            Column(Modifier.padding(16.dp)) {
                if (history.isNotEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(appText("history", appLanguage), color = Accent, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        TextButton(onClick = {
                            copyText("Calculator tape", history.joinToString("\n") { "${it.first} = ${it.second}" })
                        }) { Icon(Icons.Default.ContentCopy, null); Text("Copy tape") }
                        TextButton(onClick = { history.clear(); saveHistory() }) {
                            Text(appText("clear", appLanguage), color = Muted)
                        }
                    }
                    Column(
                        Modifier.fillMaxWidth().heightIn(max = 142.dp).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        history.forEach { (input, output) ->
                            Column(
                                Modifier.fillMaxWidth().clickable {
                                    expression = TextFieldValue(input, selection = TextRange(input.length))
                                },
                                verticalArrangement = Arrangement.spacedBy(1.dp)
                            ) {
                                Text(input, color = Muted, fontSize = 12.sp, softWrap = true)
                                Text("= $output", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Divider(color = Color(0xFF52627D))
                    Spacer(Modifier.height(8.dp))
                }
                Text("Expression", color = Muted, fontSize = 12.sp)
                OutlinedTextField(
                    value = expression,
                    onValueChange = { expression = it },
                    readOnly = true,
                    modifier = Modifier.fillMaxWidth().inputDepth(),
                    minLines = 1,
                    maxLines = 3,
                    singleLine = false,
                    textStyle = smartInputTextStyle.copy(fontSize = 20.sp),
                    colors = smartInputColors(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.None)
                )
                Text(
                    liveResult ?: if (expression.text.isBlank()) "0" else "…",
                    color = Color.White,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    softWrap = true
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    TextButton(
                        onClick = {
                            val value = liveResult ?: return@TextButton
                            copyText("Calculator expression and result", "${expression.text} = $value")
                        },
                        enabled = expression.text.isNotBlank() && liveResult != null
                    ) { Icon(Icons.Default.ContentCopy, null); Text("Copy") }
                    TextButton(
                        onClick = { copyText("Calculator expression", expression.text) },
                        enabled = expression.text.isNotBlank()
                    ) { Text("Expression") }
                    Spacer(Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = { moveCalculatorCursor(-1) }, modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 1.dp, vertical = 4.dp)) { Text("←", fontSize = 13.sp) }
                    OutlinedButton(onClick = { moveCalculatorCursor(1) }, modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 1.dp, vertical = 4.dp)) { Text("→", fontSize = 13.sp) }
                    OutlinedButton(onClick = { moveCalculatorCursor(-1, true) }, modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 1.dp, vertical = 4.dp)) { Text("− चुनें", fontSize = 10.sp) }
                    OutlinedButton(onClick = { moveCalculatorCursor(1, true) }, modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 1.dp, vertical = 4.dp)) { Text("+ चुनें", fontSize = 10.sp) }
                    OutlinedButton(onClick = {
                        expression = expression.copy(selection = TextRange(0, expression.text.length))
                    }, modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 1.dp, vertical = 4.dp)) { Text("सब", fontSize = 11.sp) }
                }
                Text("बीच में टैप करके कर्सर रखें; −/+ चुनें से अंक चुनें, फिर keypad से बदलें।",
                    color = Muted, fontSize = 10.sp)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf("MC", "MR", "M+", "M−").forEach { key ->
                        OutlinedButton(
                            onClick = {
                                when (key) {
                                    "MC" -> saveMemory(0.0)
                                    "MR" -> insertAtCursor(memory.toString())
                                    "M+" -> liveResult?.toDoubleOrNull()?.let { saveMemory(memory + it) }
                                    "M−" -> liveResult?.toDoubleOrNull()?.let { saveMemory(memory - it) }
                                }
                            },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 2.dp, vertical = 6.dp)
                        ) { Text(key, fontSize = 11.sp) }
                    }
                    Button(onClick = { useRadians = !useRadians }, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 2.dp, vertical = 6.dp)) {
                        Text(if (useRadians) "RAD" else "DEG", fontSize = 11.sp)
                    }
                }
                Spacer(Modifier.height(8.dp))
                keys.chunked(4).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        row.forEach { key ->
                            Button(
                                onClick = {
                                    when (key) {
                                        "C" -> expression = TextFieldValue("")
                                        "⌫" -> expression = deleteCalculatorText(expression)
                                        "=" -> calculate()
                                        "√", "sin", "cos", "tan", "asin", "acos", "atan", "log", "ln", "abs", "exp", "sinh", "cosh", "tanh" ->
                                            insertAtCursor(if (key == "√") "sqrt(" else "$key(")
                                        else -> insertAtCursor(key)
                                    }
                                },
                                modifier = Modifier.weight(1f).height(48.dp),
                                contentPadding = PaddingValues(0.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = if (key in listOf("=", "C")) Accent else Color(0xFF293854))
                            ) {
                                Text(key, color = if (key in listOf("=", "C")) Ink else Color.White, fontSize = 14.sp)
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Divider(color = Color(0xFF8A6338), thickness = 1.dp)
        Spacer(Modifier.height(12.dp))
        ProfessionalCalculatorTools(appLanguage)
    }
}
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun ClockScreen(onSpeak: (String) -> Unit, appLanguage: String, selectedCountryCode: String, selectedTimeZoneId: String, adsReady: Boolean, onTimeZoneChange: (String) -> Unit) {
    val clockLocale = remember(appLanguage, selectedCountryCode) {
        runCatching { Locale.Builder().setLocale(Locale.forLanguageTag(appLanguage)).setRegion(selectedCountryCode).build() }
            .getOrDefault(Locale.forLanguageTag(appLanguage))
    }
    val clockZone = remember(selectedCountryCode, selectedTimeZoneId) { java.time.ZoneId.of(selectedTimeZoneId) }
    val context = LocalContext.current
    val clockSettings = context.getSharedPreferences("smarttools_settings", android.content.Context.MODE_PRIVATE)
    val use24HourClock = clockSettings.getBoolean("clock_24_hour", false)
    val showClockSeconds = clockSettings.getBoolean("clock_show_seconds", true)
    LaunchedEffect(context) {
        val prefs = context.getSharedPreferences("smarttools_clock", android.content.Context.MODE_PRIVATE)
        val oldVideoPath = prefs.getString("video_wallpaper_file", null)
        if (!oldVideoPath.isNullOrBlank()) {
            val oldVideo = java.io.File(oldVideoPath)
            if (runCatching { oldVideo.canonicalFile.parentFile == context.filesDir.canonicalFile }.getOrDefault(false)) {
                runCatching { oldVideo.delete() }
            }
        }
        context.filesDir.listFiles()
            ?.filter { it.isFile && it.name.startsWith("clock_wallpaper_") && it.name.endsWith(".mp4") }
            ?.forEach { runCatching { it.delete() } }
        prefs.edit().remove("video_wallpaper_file").apply()
    }
    val timePattern = if (use24HourClock) {
        if (showClockSeconds) "HH:mm:ss" else "HH:mm"
    } else {
        if (showClockSeconds) "hh:mm:ss a" else "hh:mm a"
    }
    val formatter = remember(appLanguage, selectedCountryCode, use24HourClock, showClockSeconds) {
        java.time.format.DateTimeFormatter.ofPattern(timePattern, clockLocale)
    }
    var now by remember(selectedTimeZoneId) { mutableStateOf(java.time.ZonedDateTime.now(clockZone).toLocalDateTime()) }
    var timezoneMenu by remember { mutableStateOf(false) }
    val timezoneChoices = remember(selectedCountryCode) { countryTimeZoneChoices(selectedCountryCode) }
    var hourlyChime by remember {
        mutableStateOf(context.getSharedPreferences("smarttools_clock", android.content.Context.MODE_PRIVATE)
            .getBoolean("hourly_chime", false))
    }
    var chimeStatus by remember { mutableStateOf(appText("chime_off", appLanguage)) }
    val wallpaperStyles = ClockModelCatalog.models.map { model ->
        model.id to "${model.id.removePrefix("CLOCK_")} · ${model.name} — ${model.collection}"
    }
    var selectedWallpaperStyle by remember {
        val savedStyle = context.getSharedPreferences("smarttools_clock", android.content.Context.MODE_PRIVATE)
            .getString("wallpaper_style", "CLOCK_001") ?: "CLOCK_001"
        mutableStateOf(if (ClockModelCatalog.models.any { it.id == savedStyle }) savedStyle else "CLOCK_001")
    }
    var wallpaperThemeSearch by remember { mutableStateOf("") }
    var selectedClockMode by remember {
        mutableStateOf(context.getSharedPreferences("smarttools_clock", android.content.Context.MODE_PRIVATE).getString("clock_mode", "ANALOG") ?: "ANALOG")
    }
    val wallpaperManager = remember(context) { android.app.WallpaperManager.getInstance(context) }
    var wallpaperApplied by remember {
        mutableStateOf(runCatching { wallpaperManager.wallpaperInfo?.serviceName?.let { it.endsWith("Native3DClockWallpaperService") } == true }.getOrDefault(false))
    }
    var wallpaperActionStatus by remember { mutableStateOf("") }
    var showWallpaperSetupHelp by remember { mutableStateOf(false) }
    var wallpaperTarget by remember {
        mutableStateOf(context.getSharedPreferences("smarttools_clock", android.content.Context.MODE_PRIVATE).getString("wallpaper_target", "BOTH") ?: "BOTH")
    }
    var wallpaperClockScale by remember {
        mutableFloatStateOf(context.getSharedPreferences("smarttools_clock", android.content.Context.MODE_PRIVATE).getFloat("wallpaper_clock_scale", 1f))
    }
    var wallpaperClockX by remember {
        mutableFloatStateOf(context.getSharedPreferences("smarttools_clock", android.content.Context.MODE_PRIVATE).getFloat("wallpaper_clock_x", 0.5f))
    }
    var wallpaperClockY by remember {
        mutableFloatStateOf(context.getSharedPreferences("smarttools_clock", android.content.Context.MODE_PRIVATE).getFloat("wallpaper_clock_y", 0.39f))
    }
    // Gesture editor keeps draft values separate; nothing is committed until Save is pressed.
    var draftClockScale by remember { mutableFloatStateOf(wallpaperClockScale) }
    var draftClockX by remember { mutableFloatStateOf(wallpaperClockX) }
    var draftClockY by remember { mutableFloatStateOf(wallpaperClockY) }
    var clockLayoutSaved by remember { mutableStateOf(true) }
    var photoZoom by remember {
        mutableStateOf(context.getSharedPreferences("smarttools_clock", android.content.Context.MODE_PRIVATE).getFloat("photo_zoom", 1f))
    }
    var photoPanX by remember {
        mutableStateOf(context.getSharedPreferences("smarttools_clock", android.content.Context.MODE_PRIVATE).getFloat("photo_pan_x", 0f))
    }
    var photoPanY by remember {
        mutableStateOf(context.getSharedPreferences("smarttools_clock", android.content.Context.MODE_PRIVATE).getFloat("photo_pan_y", 0f))
    }
    // Photo positioning is locked during normal app use; gestures work only after explicit edit activation.
    var photoEditMode by remember { mutableStateOf(false) }
    var gestureTarget by remember { mutableStateOf("CLOCK") }
    var clockPhotoUri by remember {
        mutableStateOf(
            context.getSharedPreferences("smarttools_clock", android.content.Context.MODE_PRIVATE)
                .getString("clock_photo_file", null)?.let { Uri.fromFile(java.io.File(it)) }
                ?: context.getSharedPreferences("smarttools_clock", android.content.Context.MODE_PRIVATE)
                    .getString("clock_photo_uri", null)?.let { Uri.parse(it) }
        )
    }
    var photoStatus by remember { mutableStateOf("") }
    var showPhotoEditor by remember { mutableStateOf(clockPhotoUri != null) }
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            runCatching {
                val destination = java.io.File(context.filesDir, "smarttools_clock_face.jpg")
                context.contentResolver.openInputStream(uri)?.use { input ->
                    destination.outputStream().use { output -> input.copyTo(output) }
                } ?: error("चुनी हुई फोटो पढ़ी नहीं जा सकी।")
                val savedUri = Uri.fromFile(destination)
                clockPhotoUri = savedUri
                context.getSharedPreferences("smarttools_clock", android.content.Context.MODE_PRIVATE)
                    .edit()
                    .putString("clock_photo_file", destination.absolutePath)
                    .putString("clock_photo_uri", savedUri.toString())
                    .apply()
                photoZoom = 1f
                photoPanX = 0f
                photoPanY = 0f
                photoStatus = appText("photo_saved", appLanguage)
                draftClockScale = wallpaperClockScale
                draftClockX = wallpaperClockX
                draftClockY = wallpaperClockY
                showPhotoEditor = true
            }.onFailure {
                photoStatus = appText("photo_save_failed", appLanguage)
            }
        }
    }

    LaunchedEffect(clockZone) {
        while (true) {
            now = java.time.ZonedDateTime.now(clockZone).toLocalDateTime()
            val millisToNextSecond = 1000L - (System.currentTimeMillis() % 1000L)
            kotlinx.coroutines.delay(millisToNextSecond.coerceIn(50L, 1000L))
        }
    }

    fun setHourlyChime(enabled: Boolean) {
        val prefs = context.getSharedPreferences("smarttools_clock", android.content.Context.MODE_PRIVATE)
        prefs.edit().putBoolean("hourly_chime", enabled).apply()
        hourlyChime = enabled
        val alarmManager = context.getSystemService(android.content.Context.ALARM_SERVICE) as android.app.AlarmManager
        val alarmIntent = Intent(context, HourlyChimeReceiver::class.java)
        val pending = android.app.PendingIntent.getBroadcast(
            context, 7301, alarmIntent,
            android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE
        )
        if (enabled) {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S &&
                !alarmManager.canScheduleExactAlarms()) {
                chimeStatus = appText("chime_permission", appLanguage)
                val settingsIntent = Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                    data = android.net.Uri.parse("package:" + context.packageName)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                runCatching { context.startActivity(settingsIntent) }
                return
            }
            val triggerAtMillis = nextHourlyChimeInstant(
                java.time.ZonedDateTime.now(clockZone)
            ).toEpochMilli()
            val scheduled = runCatching {
                alarmManager.setExactAndAllowWhileIdle(
                    android.app.AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pending
                )
            }.recoverCatching {
                alarmManager.setAndAllowWhileIdle(
                    android.app.AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pending
                )
            }.isSuccess
            chimeStatus = appText(
                if (scheduled) "chime_enabled" else "chime_permission",
                appLanguage
            )
        } else {
            alarmManager.cancel(pending)
            chimeStatus = appText("chime_disabled", appLanguage)
        }
    }

    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF101827)),
        shape = RoundedCornerShape(28.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 14.dp)
    ) {
        Column(
            Modifier.fillMaxWidth().padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(if (appLanguage == "hi" || appLanguage == "ne") "स्थानीय समय क्षेत्र" else "Local time zone", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    Text(selectedTimeZoneId, color = Muted, fontSize = 11.sp)
                }
                Box {
                    OutlinedButton(onClick = { timezoneMenu = true }) {
                        Icon(Icons.Default.Public, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(if (appLanguage == "hi" || appLanguage == "ne") "शहर चुनें" else "Choose city")
                    }
                    DropdownMenu(expanded = timezoneMenu, onDismissRequest = { timezoneMenu = false }) {
                        Column(Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState())) {
                            timezoneChoices.forEach { zoneId ->
                                DropdownMenuItem(
                                    text = { Text(zoneId.substringAfterLast('/').replace('_', ' '), color = Color.White) },
                                    onClick = { onTimeZoneChange(zoneId); timezoneMenu = false }
                                )
                            }
                        }
                    }
                }
            }
            Text(appText("clock_studio_title", appLanguage), color = Accent, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 3.sp)
            if (selectedClockMode == "ANALOG") {
                if (clockPhotoUri != null) {
                    InteractiveClockWallpaperPreview(
                        photoUri = clockPhotoUri,
                        style = selectedWallpaperStyle,
                        now = now,
                        clockX = wallpaperClockX,
                        clockY = wallpaperClockY,
                        clockScale = wallpaperClockScale,
                        photoEditMode = photoEditMode,
                        gestureTarget = gestureTarget,
                        photoZoom = photoZoom,
                        photoPanX = photoPanX,
                        photoPanY = photoPanY,
                        onPhotoTransform = { zoom, panX, panY ->
                            photoZoom = zoom
                            photoPanX = panX
                            photoPanY = panY
                        },
                        onLongPressToEdit = { photoEditMode = true },
                        onTransform = { x, y, scale ->
                            wallpaperClockX = x
                            wallpaperClockY = y
                            wallpaperClockScale = scale
                            draftClockX = x
                            draftClockY = y
                            draftClockScale = scale
                        }
                    )
                } else {
                    MechanicalClock3DPreview(
                        spec = ClockModelCatalog.models.firstOrNull { it.id == selectedWallpaperStyle } ?: ClockModelCatalog.models.first(),
                        modifier = Modifier.fillMaxWidth().aspectRatio(1f).padding(8.dp)
                    )
                }
                Text(now.format(formatter), color = Color(0xFFFFD778), fontSize = 27.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp, maxLines = 1, softWrap = false)
                Text(
                    Locale("", selectedCountryCode).getDisplayCountry(clockLocale) + " · " + clockZone.id,
                    color = Muted, fontSize = 11.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
                Text(now.format(java.time.format.DateTimeFormatter.ofPattern("EEEE, dd MMMM yyyy", clockLocale)), color = Muted, fontSize = 13.sp, maxLines = 2, softWrap = true, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
    
            } else {
                Box(
                    Modifier.size(250.dp).background(
                        Brush.radialGradient(listOf(Color(0xFF314D70), Color(0xFF101827), Color(0xFF080D16))),
                        RoundedCornerShape(34.dp)
                    ).border(2.dp, Color(0xFFFFD778), RoundedCornerShape(34.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("SMART DIGITAL", color = Accent, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                        Text(now.format(java.time.format.DateTimeFormatter.ofPattern("HH:mm", clockLocale)),
                            color = Color(0xFFFFD778), fontSize = 52.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp, maxLines = 1)
                        if (showClockSeconds) Text(now.format(java.time.format.DateTimeFormatter.ofPattern("ss", clockLocale)),
                            color = Color(0xFFFF806C), fontSize = 28.sp, fontWeight = FontWeight.Bold)
                        Text(now.format(java.time.format.DateTimeFormatter.ofPattern("EEEE, dd MMM yyyy", clockLocale)),
                            color = Color.White, fontSize = 12.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    }
                }
            }
            OutlinedButton(
                onClick = {
                    photoPicker.launch(
                        androidx.activity.result.PickVisualMediaRequest(
                            ActivityResultContracts.PickVisualMedia.ImageOnly
                        )
                    )
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.AddPhotoAlternate, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(
                    if (clockPhotoUri != null) {
                        if (appLanguage == "hi") "फोटो बदलें / दूसरी फोटो चुनें" else "Change background photo"
                    } else {
                        if (appLanguage == "hi") "गैलरी से बैकग्राउंड फोटो चुनें" else "Choose background photo from Gallery"
                    }
                )
            }
            if (clockPhotoUri != null) {
                OutlinedButton(
                    onClick = {
                        val prefs = context.getSharedPreferences("smarttools_clock", android.content.Context.MODE_PRIVATE)
                        val savedPath = prefs.getString("clock_photo_file", null)
                        prefs.edit().remove("clock_photo_file").remove("clock_photo_uri").apply()
                        savedPath?.let { path -> runCatching { java.io.File(path).delete() } }
                        runCatching { java.io.File(context.filesDir, "smarttools_clock_face.jpg").delete() }
                        clockPhotoUri = null
                        showPhotoEditor = false
                        photoEditMode = false
                        photoStatus = if (appLanguage == "hi") "फोटो हट गई। अब बिना फोटो के घड़ी लगा सकते हैं।" else "Photo removed. You can now use the clock without a photo."
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (appLanguage == "hi") "फोटो हटाएँ — बिना फोटो की घड़ी" else "Remove photo — use clock without photo")
                }
            }
            if (selectedClockMode == "ANALOG") {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("%02d".format(now.hour), color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                    Text(appText("hour", appLanguage), color = Muted, fontSize = 10.sp)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("%02d".format(now.minute), color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                    Text(appText("minute", appLanguage), color = Muted, fontSize = 10.sp)
                }
                if (showClockSeconds) Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("%02d".format(now.second), color = Color(0xFFFF806C), fontSize = 24.sp, fontWeight = FontWeight.Bold)
                    Text(appText("second", appLanguage), color = Muted, fontSize = 10.sp)
                }
                }
            }
            Button(onClick = { onSpeak(spokenTimePrefix(appLanguage) + now.format(formatter)) }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.VolumeUp, null); Spacer(Modifier.width(8.dp)); Text(appText("current_time_speak", appLanguage))
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(appText("hourly_announce", appLanguage), color = Color.White, fontWeight = FontWeight.SemiBold)
                    Text(chimeStatus, color = Muted, fontSize = 11.sp)
                }
                Switch(checked = hourlyChime, onCheckedChange = { setHourlyChime(it) })
            }
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Panel),
                shape = RoundedCornerShape(22.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
            ) {
                Column(
                    Modifier.fillMaxWidth().padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = selectedClockMode == "ANALOG", onClick = {
                            selectedClockMode = "ANALOG"
                            context.getSharedPreferences("smarttools_clock", android.content.Context.MODE_PRIVATE)
                                .edit().putString("clock_mode", "ANALOG").apply()
                        }, label = { Text(appText("analog", appLanguage)) })
                        FilterChip(selected = selectedClockMode == "DIGITAL", onClick = {
                            selectedClockMode = "DIGITAL"
                            context.getSharedPreferences("smarttools_clock", android.content.Context.MODE_PRIVATE)
                                .edit().putString("clock_mode", "DIGITAL").apply()
                        }, label = { Text(appText("digital", appLanguage)) })
                    }
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 76.dp),
                        modifier = Modifier.fillMaxWidth().height(236.dp),
                        contentPadding = PaddingValues(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(wallpaperStyles, key = { it.first }) { (key, label) ->
                            val active = selectedWallpaperStyle == key
                            val model = ClockModelCatalog.models.firstOrNull { it.id == key }
                                ?: ClockModelCatalog.models.first()
                            Column(
                                Modifier.fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (active) Accent.copy(alpha = .12f) else Color(0xFF18243A))
                                    .border(
                                        if (active) 2.dp else 1.dp,
                                        if (active) Accent else Color(0xFF52627D),
                                        RoundedCornerShape(12.dp)
                                    )
                                    .clickable {
                                        selectedWallpaperStyle = key
                                        context.getSharedPreferences("smarttools_clock", android.content.Context.MODE_PRIVATE)
                                            .edit().putString("wallpaper_style", key).apply()
                                    }
                                    .padding(vertical = 6.dp, horizontal = 3.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                ClockStyleThumbnail(model)
                                Text(
                                    label.substringAfter("·").substringBefore("—").trim(),
                                    color = if (active) Accent else Color.White,
                                    fontSize = 9.sp,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                )
                                Text(
                                    key.removePrefix("CLOCK_"),
                                    color = Muted,
                                    fontSize = 8.sp,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                    Column(
                            Modifier.fillMaxWidth().background(Color(0xFF101827), RoundedCornerShape(18.dp)).padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            InteractiveClockWallpaperPreview(
                                photoUri = clockPhotoUri,
                                style = selectedWallpaperStyle,
                                now = now,
                                clockX = draftClockX,
                                clockY = draftClockY,
                                clockScale = draftClockScale,
                                photoEditMode = photoEditMode,
                                gestureTarget = gestureTarget,
                                photoZoom = photoZoom,
                                photoPanX = photoPanX,
                                photoPanY = photoPanY,
                                onPhotoTransform = { zoom, panX, panY ->
                                    photoZoom = zoom
                                    photoPanX = panX
                                    photoPanY = panY
                                },
                                onLongPressToEdit = { photoEditMode = true },
                                onTransform = { x, y, scale ->
                                    draftClockX = x
                                    draftClockY = y
                                    draftClockScale = scale
                                }
                            )
                            if (photoEditMode) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FilterChip(
                                        selected = gestureTarget == "CLOCK",
                                        onClick = { gestureTarget = "CLOCK" },
                                        label = { Text(if (appLanguage == "hi") "घड़ी सेट करें" else "Edit clock") }
                                    )
                                    if (clockPhotoUri != null) {
                                        FilterChip(
                                            selected = gestureTarget == "PHOTO",
                                            onClick = { gestureTarget = "PHOTO" },
                                            label = { Text(if (appLanguage == "hi") "फोटो सेट करें" else "Edit photo") }
                                        )
                                    }
                                    Spacer(Modifier.weight(1f))
                                    TextButton(onClick = { photoEditMode = false }) {
                                        Text(if (appLanguage == "hi") "लॉक करें" else "Lock")
                                    }
                                }
                                Text(
                                    if (appLanguage == "hi") "दो उंगलियों से ज़ूम करें और एक उंगली से खिसकाएँ।" else "Pinch to zoom and drag with one finger.",
                                    color = Muted,
                                    fontSize = 11.sp
                                )
                            } else {
                                TextButton(onClick = { photoEditMode = true }) {
                                    Text(if (appLanguage == "hi") "घड़ी / फोटो अनलॉक करके एडिट करें" else "Unlock clock / photo to edit")
                                }
                            }
                            Text(if (appLanguage == "hi") "वॉलपेपर कहाँ लगाना है?" else "Choose wallpaper destination",
                                color = Color.White, fontWeight = FontWeight.SemiBold)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                FilterChip(
                                    selected = wallpaperTarget == "LOCK",
                                    onClick = { wallpaperTarget = "LOCK" },
                                    label = { Text(if (appLanguage == "hi") "Lock Screen" else "Lock Screen") }
                                )
                                FilterChip(
                                    selected = wallpaperTarget == "HOME",
                                    onClick = { wallpaperTarget = "HOME" },
                                    label = { Text(if (appLanguage == "hi") "Home Screen" else "Home Screen") }
                                )
                                FilterChip(
                                    selected = wallpaperTarget == "BOTH",
                                    onClick = { wallpaperTarget = "BOTH" },
                                    label = { Text(if (appLanguage == "hi") "दोनों" else "Both") }
                                )
                            }
                            val openWallpaperSetup = {
                                val prefs = context.getSharedPreferences("smarttools_clock", android.content.Context.MODE_PRIVATE)
                                wallpaperClockScale = draftClockScale
                                wallpaperClockX = draftClockX
                                wallpaperClockY = draftClockY
                                prefs.edit()
                                    .putString("wallpaper_target", wallpaperTarget)
                                    .putFloat("wallpaper_clock_scale", draftClockScale)
                                    .putFloat("wallpaper_clock_x", draftClockX)
                                    .putFloat("wallpaper_clock_y", draftClockY)
                                    .putFloat("photo_zoom", photoZoom)
                                    .putFloat("photo_pan_x", photoPanX)
                                    .putFloat("photo_pan_y", photoPanY)
                                    .putString("wallpaper_style", selectedWallpaperStyle)
                                    .apply()
                                photoEditMode = false
                                val intent = Intent(android.app.WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).apply {
                                    putExtra(android.app.WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,
                                        android.content.ComponentName(context, Native3DClockWallpaperService::class.java))
                                }
                                runCatching { context.startActivity(intent) }
                                    .onFailure { wallpaperActionStatus = appText("wallpaper_open_failed", appLanguage) }
                            }
                            Button(
                                onClick = {
                                    val activity = context as? Activity
                                    if (activity == null) {
                                        wallpaperActionStatus = appText("wallpaper_open_failed", appLanguage)
                                    } else if (!adsReady) {
                                        // Do not send a rewarded-ad request unless UMP has
                                        // allowed requests and the Mobile Ads SDK is initialized.
                                        // Wallpaper setup remains available without an ad.
                                        openWallpaperSetup()
                                    } else {
                                        RewardedAd.load(
                                            activity,
                                            WATCH_WALLPAPER_REWARDED_AD_UNIT_ID,
                                            AdRequest.Builder().build(),
                                            object : RewardedAdLoadCallback() {
                                                override fun onAdLoaded(ad: RewardedAd) {
                                                    ad.fullScreenContentCallback = object : FullScreenContentCallback() {
                                                        override fun onAdShowedFullScreenContent() {
                                                            Log.i("CalendarAds", "Wallpaper rewarded ad shown")
                                                        }
                                                        override fun onAdDismissedFullScreenContent() {
                                                            Log.i("CalendarAds", "Wallpaper rewarded ad dismissed")
                                                        }
                                                        override fun onAdFailedToShowFullScreenContent(error: AdError) {
                                                            Log.e("CalendarAds", "Wallpaper rewarded ad failed to show: ${error.message}")
                                                            openWallpaperSetup()
                                                        }
                                                    }
                                                    ad.show(activity) {
                                                        Log.i("CalendarAds", "Wallpaper rewarded ad reward earned")
                                                        openWallpaperSetup()
                                                    }
                                                }
                                                override fun onAdFailedToLoad(error: LoadAdError) {
                                                    Log.e("CalendarAds", "Wallpaper rewarded ad failed: code=${error.code}, domain=${error.domain}, message=${error.message}")
                                                    openWallpaperSetup()
                                                }
                                            }
                                        )
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.Wallpaper, null)
                                Spacer(Modifier.width(8.dp))
                                Text(appText("apply_wallpaper", appLanguage))
                            }
                        }
            }
            }
            OutlinedButton(
                onClick = {
                    wallpaperApplied = runCatching { wallpaperManager.wallpaperInfo?.serviceName?.endsWith("Native3DClockWallpaperService") == true }.getOrDefault(false)
                    wallpaperActionStatus = appText(if (wallpaperApplied) "wallpaper_check_active" else "wallpaper_check_inactive", appLanguage)
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text(appText("check_wallpaper", appLanguage)) }
            OutlinedButton(
                onClick = {
                    runCatching {
                        wallpaperManager.clear()
                        wallpaperApplied = false
                        wallpaperActionStatus = appText("wallpaper_disabled", appLanguage)
                    }.onFailure {
                        wallpaperActionStatus = appText("wallpaper_disable_failed", appLanguage)
                    }
                },
                enabled = wallpaperApplied,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.Wallpaper, null); Spacer(Modifier.width(8.dp)); Text(appText("disable_wallpaper", appLanguage))
            }
            Text(appText(if (wallpaperApplied) "wallpaper_active" else "wallpaper_inactive", appLanguage), color = if (wallpaperApplied) Accent else Muted, fontSize = 12.sp)
            if (wallpaperActionStatus.isNotBlank()) Text(wallpaperActionStatus, color = Muted, fontSize = 11.sp)
        }
    }
    Spacer(Modifier.height(16.dp))
    WorldClockCard(appLanguage, selectedCountryCode)
}


// Live worldwide exchange-rate model used by the searchable currency selectors.
// Country labels and live automatic conversion are rendered by ToolsScreen.
private data class FxQuote(val rate: Double, val date: String)
private data class FxCurrencyOption(
    val countryCode: String,
    val countryName: String,
    val code: String
) {
    fun displayName(): String = "$countryName · $code"
}
private data class CachedFxRates(val fetchedAt: Long, val json: JSONObject)

private fun buildFxCurrencyOptions(codes: List<String>, language: String): List<FxCurrencyOption> {
    val available = codes.toSet()
    val displayLocale = Locale.forLanguageTag(language.ifBlank { "en" })
    return Locale.getISOCountries().mapNotNull { countryCode ->
        runCatching {
            val currencyCode = Currency.getInstance(Locale("", countryCode)).currencyCode
            if (currencyCode !in available) return@runCatching null
            val countryName = Locale("", countryCode).getDisplayCountry(displayLocale)
            if (countryName.isBlank()) null else FxCurrencyOption(countryCode, countryName, currencyCode)
        }.getOrNull()
    }.sortedBy { it.countryName.lowercase(displayLocale) }
}
private val fxRatesCache = mutableMapOf<String, CachedFxRates>()
private val fxPopularCodes = listOf("NPR", "USD", "INR", "MYR", "EUR", "GBP", "AED", "SAR", "QAR", "KWD", "CNY", "JPY", "AUD", "CAD", "SGD")

private suspend fun fetchFxRates(baseCode: String, forceRefresh: Boolean = false): JSONObject = withContext(Dispatchers.IO) {
    val base = baseCode.uppercase(Locale.ROOT)
    val now = System.currentTimeMillis()
    val cached = synchronized(fxRatesCache) {
        fxRatesCache[base]?.takeIf { !forceRefresh && now - it.fetchedAt < 60L * 60L * 1000L }
    }
    cached?.json ?: run {
        val connection = URL("https://open.er-api.com/v6/latest/$base").openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "GET"
            connection.connectTimeout = 12000
            connection.readTimeout = 12000
            connection.setRequestProperty("Accept", "application/json")
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val body = stream.bufferedReader().use { it.readText() }
            if (status !in 200..299) throw IllegalStateException("Exchange-rate service returned HTTP $status")
            val response = JSONObject(body)
            if (response.optString("result") != "success" || !response.has("rates")) {
                throw IllegalStateException("Exchange-rate service did not return rates")
            }
            synchronized(fxRatesCache) { fxRatesCache[base] = CachedFxRates(now, response) }
            response
        } finally {
            connection.disconnect()
        }
    }
}

private suspend fun fetchFxQuote(from: String, to: String, forceRefresh: Boolean = false): FxQuote {
    val json = fetchFxRates(from, forceRefresh)
    val rates = json.getJSONObject("rates")
    if (!rates.has(to)) throw IllegalArgumentException("Currency $to is not available from the rate provider")
    return FxQuote(rates.getDouble(to), json.optString("time_last_update_utc", "Latest available"))
}

private suspend fun fetchFxCurrencyCodes(): List<String> {
    val json = fetchFxRates("USD")
    val rates = json.getJSONObject("rates")
    val available = rates.keys().asSequence().map { it.uppercase(Locale.ROOT) }
        .filter { it.matches(Regex("[A-Z]{3}")) }.toSet()
    val popular = fxPopularCodes.filter { it in available }
    return popular + (available - popular.toSet()).sorted()
}

@Composable
private fun FxCurrencyPicker(
    label: String,
    value: String,
    options: List<FxCurrencyOption>,
    enabled: Boolean,
    onSelected: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    val selected = options.firstOrNull { it.countryCode == value }
    val filtered = remember(options, query) {
        if (query.isBlank()) options else options.filter { option ->
            option.countryName.contains(query.trim(), true) ||
                option.countryCode.contains(query.trim(), true) ||
                option.code.contains(query.trim(), true)
        }
    }
    Box(Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = selected?.displayName() ?: value,
            onValueChange = {},
            readOnly = true,
            enabled = enabled,
            label = { Text(label) },
            trailingIcon = { Icon(Icons.Default.ArrowDropDown, contentDescription = "Choose country and currency") },
            modifier = Modifier.fillMaxWidth(),
            textStyle = smartInputTextStyle,
            colors = smartInputColors(),
            singleLine = true
        )
        Box(Modifier.matchParentSize().clickable(enabled = enabled) { expanded = true })
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }, modifier = Modifier.heightIn(max = 360.dp).background(Panel)) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search country or currency code") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                textStyle = smartInputTextStyle,
                colors = smartInputColors()
            )
            filtered.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option.displayName(), color = Color.White) },
                    onClick = { onSelected(option.code); expanded = false; query = "" }
                )
            }
            if (filtered.isEmpty()) {
                DropdownMenuItem(text = { Text("No matching country or currency", color = Muted) }, onClick = { expanded = false })
            }
        }
    }
}

private data class TranslationLanguage(val name: String, val code: String)
private val translationLanguages = listOf(
    TranslationLanguage("Afrikaans", "af"), TranslationLanguage("Albanian", "sq"),
    TranslationLanguage("Arabic", "ar"), TranslationLanguage("Belarusian", "be"),
    TranslationLanguage("Bengali", "bn"), TranslationLanguage("Bulgarian", "bg"),
    TranslationLanguage("Catalan", "ca"), TranslationLanguage("Chinese", "zh"),
    TranslationLanguage("Croatian", "hr"), TranslationLanguage("Czech", "cs"),
    TranslationLanguage("Danish", "da"), TranslationLanguage("Dutch", "nl"),
    TranslationLanguage("English", "en"), TranslationLanguage("Esperanto", "eo"),
    TranslationLanguage("Estonian", "et"), TranslationLanguage("Persian", "fa"),
    TranslationLanguage("Finnish", "fi"), TranslationLanguage("French", "fr"),
    TranslationLanguage("Galician", "gl"), TranslationLanguage("Georgian", "ka"),
    TranslationLanguage("German", "de"), TranslationLanguage("Greek", "el"),
    TranslationLanguage("Gujarati", "gu"), TranslationLanguage("Haitian Creole", "ht"),
    TranslationLanguage("Hebrew", "he"), TranslationLanguage("Hindi", "hi"),
    TranslationLanguage("Hungarian", "hu"), TranslationLanguage("Icelandic", "is"),
    TranslationLanguage("Indonesian", "id"), TranslationLanguage("Irish", "ga"),
    TranslationLanguage("Italian", "it"), TranslationLanguage("Japanese", "ja"),
    TranslationLanguage("Kannada", "kn"), TranslationLanguage("Kazakh", "kk"),
    TranslationLanguage("Khmer", "km"), TranslationLanguage("Korean", "ko"),
    TranslationLanguage("Latvian", "lv"), TranslationLanguage("Lithuanian", "lt"),
    TranslationLanguage("Macedonian", "mk"), TranslationLanguage("Malay", "ms"),
    TranslationLanguage("Marathi", "mr"), TranslationLanguage("Maltese", "mt"),
    TranslationLanguage("Norwegian", "no"), TranslationLanguage("Polish", "pl"),
    TranslationLanguage("Portuguese", "pt"), TranslationLanguage("Romanian", "ro"),
    TranslationLanguage("Russian", "ru"), TranslationLanguage("Slovak", "sk"),
    TranslationLanguage("Slovenian", "sl"), TranslationLanguage("Spanish", "es"),
    TranslationLanguage("Swahili", "sw"), TranslationLanguage("Swedish", "sv"),
    TranslationLanguage("Tagalog", "tl"), TranslationLanguage("Tamil", "ta"),
    TranslationLanguage("Telugu", "te"), TranslationLanguage("Thai", "th"),
    TranslationLanguage("Turkish", "tr"), TranslationLanguage("Ukrainian", "uk"),
    TranslationLanguage("Urdu", "ur"), TranslationLanguage("Vietnamese", "vi"), TranslationLanguage("Welsh", "cy")
)


// Keep the picker limited to languages supported by the installed ML Kit SDK.
private val supportedTranslationLanguages = translationLanguages.filter {
    it.code in TranslateLanguage.getAllLanguages()
}
@Composable
private fun TranslatorCard(language: String, compact: Boolean = false) {
    var sourceCode by remember { mutableStateOf("en") }
    var targetCode by remember { mutableStateOf("hi") }
    var sourceText by remember { mutableStateOf("") }
    var targetText by remember { mutableStateOf("") }
    var sourceOutput by remember { mutableStateOf("") }
    var targetOutput by remember { mutableStateOf("") }
    var sourceOutputLanguage by remember { mutableStateOf("hi") }
    var targetOutputLanguage by remember { mutableStateOf("en") }
    var status by remember { mutableStateOf("Choose two languages and start speaking.") }
    var busy by remember { mutableStateOf(false) }
    var listening by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf(false) }
    var conversationMode by remember { mutableStateOf(!compact) }
    var activeSide by remember { mutableStateOf("A") }
    var speechSourceCode by remember { mutableStateOf("en") }
    var speechTargetCode by remember { mutableStateOf("hi") }
    val context = LocalContext.current
    val ttsReady = remember { mutableStateOf(false) }
    val tts = remember(context) { TextToSpeech(context) { ttsReady.value = it == TextToSpeech.SUCCESS } }
    val translatorPool = remember { mutableMapOf<String, Translator>() }
    val translationCache = remember { LinkedHashMap<String, String>(128, 0.75f, true) }
    var requestSequence by remember { mutableIntStateOf(0) }
    var immediateSpeechText by remember { mutableStateOf<String?>(null) }
    DisposableEffect(tts, translatorPool) {
        onDispose {
            translatorPool.values.forEach { translator -> runCatching { translator.close() } }
            translatorPool.clear()
            runCatching { tts.stop() }
            runCatching { tts.shutdown() }
        }
    }

    fun copyTranslation(text: String) {
        if (text.isBlank()) return
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("Calendar Watch & Translator translation", text))
        status = "कॉपी हो गया"
        error = false
    }

    fun speakTranslated(text: String, languageCode: String) {
        if (text.isBlank()) return
        // Replace any speech still playing before speaking the newest translation.
        runCatching { tts.stop() }
        if (!ttsReady.value) {
            status = "आवाज़ सेवा अभी तैयार नहीं है। कुछ देर बाद फिर सुनें।"
            error = true
            return
        }
        val languageResult = tts.setLanguage(Locale.forLanguageTag(languageCode))
        if (languageResult == TextToSpeech.LANG_MISSING_DATA ||
            languageResult == TextToSpeech.LANG_NOT_SUPPORTED) {
            status = "इस भाषा की आवाज़ इस डिवाइस में उपलब्ध नहीं है। फोन की Text-to-Speech भाषा सेटिंग जाँचें।"
            error = true
            return
        }
        val speechResult = try {
            tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "smarttools-interpreter")
        } catch (_: Exception) {
            TextToSpeech.ERROR
        }
        if (speechResult == TextToSpeech.ERROR) {
            status = "आवाज़ शुरू नहीं हो पाई। फोन की Text-to-Speech सेवा जाँचें और फिर कोशिश करें।"
            error = true
        } else {
            status = "अनुवाद की आवाज़ चल रही है…"
            error = false
        }
    }

    fun translateTurn(text: String, from: String, to: String, onResult: (String) -> Unit) {
        val phrase = text.trim()
        if (phrase.isBlank()) {
            status = "पहले बोलें या टेक्स्ट लिखें।"
            error = true
            return
        }
        val requestId = ++requestSequence
        if (from == to) {
            onResult(phrase)
            status = "दोनों भाषाएँ एक जैसी हैं।"
            error = false
            busy = false
            return
        }
        val cacheKey = "$from>$to:$phrase"
        translationCache[cacheKey]?.let { cached ->
            onResult(cached)
            busy = false
            status = "अनुवाद तैयार · कैश से"
            error = false
            return
        }
        busy = true
        error = false
        status = "अनुवाद तैयार हो रहा है…"
        val pairKey = "$from>$to"
        val translator = try {
            translatorPool.getOrPut(pairKey) {
                Translation.getClient(
                    TranslatorOptions.Builder().setSourceLanguage(from).setTargetLanguage(to).build()
                )
            }
        } catch (_: Exception) {
            if (requestId == requestSequence) {
                busy = false
                error = true
                status = "अनुवाद सेवा शुरू नहीं हो पाई। भाषा चुनकर फिर कोशिश करें।"
            }
            return
        }
        try {
            translator.downloadModelIfNeeded()
                .addOnSuccessListener {
                    if (requestId != requestSequence) return@addOnSuccessListener
                    try {
                        translator.translate(phrase)
                            .addOnSuccessListener { output ->
                                if (requestId != requestSequence) return@addOnSuccessListener
                                translationCache[cacheKey] = output
                                while (translationCache.size > 120) {
                                    val oldest = translationCache.entries.iterator()
                                    if (oldest.hasNext()) { oldest.next(); oldest.remove() } else break
                                }
                                try {
                                    onResult(output)
                                    status = "अनुवाद पूरा हुआ · इस डिवाइस पर प्रोसेस किया गया।"
                                    error = false
                                } catch (_: Exception) {
                                    status = "अनुवाद मिल गया, लेकिन परिणाम दिखाने में समस्या हुई।"
                                    error = true
                                } finally {
                                    busy = false
                                }
                            }
                            .addOnFailureListener {
                                if (requestId != requestSequence) return@addOnFailureListener
                                status = "अनुवाद नहीं हो पाया। टेक्स्ट और भाषा जाँचकर फिर कोशिश करें।"
                                error = true
                                busy = false
                            }
                    } catch (_: Exception) {
                        if (requestId == requestSequence) {
                            status = "अनुवाद शुरू नहीं हो पाया। दोबारा कोशिश करें।"
                            error = true
                            busy = false
                        }
                    }
                }
                .addOnFailureListener {
                    if (requestId != requestSequence) return@addOnFailureListener
                    status = "भाषा मॉडल डाउनलोड नहीं हुआ। इंटरनेट कनेक्शन जाँचें और फिर कोशिश करें।"
                    error = true
                    busy = false
                }
        } catch (_: Exception) {
            if (requestId == requestSequence) {
                status = "अनुवाद शुरू नहीं हो पाया। दोबारा कोशिश करें।"
                error = true
                busy = false
            }
        }
    }

    // Warm the currently selected language pair so the first spoken or typed
    // phrase does not have to create a new translator and start model setup.
    LaunchedEffect(sourceCode, targetCode) {
        if (sourceCode != targetCode) {
            // Warm both conversation directions; B -> A must not wait for its
            // first model preparation while A -> B is already warm.
            listOf(sourceCode to targetCode, targetCode to sourceCode).forEach { (from, to) ->
                runCatching {
                    val pairKey = "$from>$to"
                    val translator = translatorPool.getOrPut(pairKey) {
                        Translation.getClient(
                            TranslatorOptions.Builder().setSourceLanguage(from).setTargetLanguage(to).build()
                        )
                    }
                    translator.downloadModelIfNeeded()
                }
            }
        }
    }

    // Translate after a short pause; changing the text restarts this effect.
    // Results from older requests are ignored by translateTurn's request token.
    LaunchedEffect(sourceText, sourceCode, targetCode) {
        if (immediateSpeechText == sourceText) {
            immediateSpeechText = null
            return@LaunchedEffect
        }
        immediateSpeechText = null
        val phrase = sourceText.trim()
        if (phrase.isBlank()) {
            sourceOutput = ""
            return@LaunchedEffect
        }
        delay(300)
        val outputLanguage = targetCode
        sourceOutputLanguage = outputLanguage
        translateTurn(phrase, sourceCode, outputLanguage) { sourceOutput = it }
    }

    var pendingSpeechIntent by remember { mutableStateOf<Intent?>(null) }
    val speechLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        listening = false
        val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.trim()
        if (result.resultCode == Activity.RESULT_OK && !spoken.isNullOrBlank()) {
            if (activeSide == "A") {
                immediateSpeechText = spoken
                sourceText = spoken
                translateTurn(spoken, speechSourceCode, speechTargetCode) { translated ->
                    sourceOutput = translated
                    sourceOutputLanguage = speechTargetCode
                    speakTranslated(translated, speechTargetCode)
                }
            } else {
                targetText = spoken
                translateTurn(spoken, speechTargetCode, speechSourceCode) { translated ->
                    targetOutput = translated
                    targetOutputLanguage = speechSourceCode
                    speakTranslated(translated, speechSourceCode)
                }
            }
        } else {
            status = "आवाज़ नहीं मिली। फिर से बोलें या टेक्स्ट लिखें।"
            error = false
        }
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val intent = pendingSpeechIntent
        if (granted && intent != null) {
            listening = true
            runCatching { speechLauncher.launch(intent) }
                .onFailure { listening = false; status = "इस डिवाइस पर Speech Recognition उपलब्ध नहीं है।"; error = true }
        } else {
            listening = false
            status = if (granted) "माइक शुरू नहीं हो पाया। दोबारा कोशिश करें।" else "माइक इस्तेमाल करने के लिए अनुमति दें।"
            error = true
        }
        pendingSpeechIntent = null
    }
    fun startVoiceInput(side: String) {
        // Stop stale speech and invalidate in-flight translation before listening.
        runCatching { tts.stop() }
        requestSequence += 1
        busy = false
        immediateSpeechText = null
        activeSide = side
        speechSourceCode = sourceCode
        speechTargetCode = targetCode
        val spokenLanguage = if (side == "A") speechSourceCode else speechTargetCode
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, spokenLanguage)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, spokenLanguage)
            putExtra(RecognizerIntent.EXTRA_PROMPT, if (side == "A") "Person A बोलें" else "Person B बोलें")
        }
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            listening = true
            runCatching { speechLauncher.launch(intent) }
                .onFailure { listening = false; status = "इस डिवाइस पर Speech Recognition उपलब्ध नहीं है।"; error = true }
        } else {
            listening = true
            pendingSpeechIntent = intent
            runCatching { permissionLauncher.launch(Manifest.permission.RECORD_AUDIO) }
                .onFailure { listening = false; pendingSpeechIntent = null; status = "माइक अनुमति अनुरोध शुरू नहीं हो पाया।"; error = true }
        }
    }

    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color(0xFF241417)), shape = RoundedCornerShape(24.dp), elevation = CardDefaults.cardElevation(defaultElevation = 16.dp)) {
        Column(
            Modifier.fillMaxWidth()
                .background(Brush.linearGradient(listOf(Color(0xFF51403A), Color(0xFF281B20), Color(0xFF160F16))))
                .border(2.dp, Brush.linearGradient(listOf(Color(0xFFFFE7A8), Color(0xFF9A593D), Color(0xFFFFD27A))), RoundedCornerShape(24.dp))
                .padding(if (compact) 8.dp else 14.dp),
            verticalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(appText("conversation_title", language), color = Accent, fontWeight = FontWeight.ExtraBold, fontSize = if (compact) 10.sp else 17.sp, letterSpacing = 1.sp)
                }
                Icon(Icons.Default.Translate, contentDescription = null, tint = Accent, modifier = Modifier.size(if (compact) 17.dp else 30.dp))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 8.dp)) {
                FilterChip(selected = conversationMode, onClick = { conversationMode = true }, enabled = !busy && !listening, label = { Text(appText("conversation_mode", language)) })
                FilterChip(selected = !conversationMode, onClick = { conversationMode = false }, enabled = !busy && !listening, label = { Text(appText("single_mode", language)) })
                Spacer(Modifier.weight(1f))
                IconButton(enabled = !busy && !listening, onClick = {
                    val oldSource = sourceCode
                    sourceCode = targetCode
                    targetCode = oldSource
                    val oldText = sourceText
                    sourceText = targetText
                    targetText = oldText
                    sourceOutput = ""
                    targetOutput = ""
                    sourceOutputLanguage = targetCode
                    targetOutputLanguage = sourceCode
                }) { Icon(Icons.Default.SwapHoriz, contentDescription = appText("swap", language), tint = Accent) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 8.dp)) {
                LanguagePicker(appText("person_a", language), sourceCode, Modifier.weight(1f), language, enabled = !busy && !listening) { sourceCode = it; sourceOutput = "" }
                LanguagePicker(appText("person_b", language), targetCode, Modifier.weight(1f), language, enabled = !busy && !listening) { targetCode = it; targetOutput = "" }
            }
            if (conversationMode) {
                ConversationSideCard(
                    title = appText("person_a", language).uppercase() + " · " + (supportedTranslationLanguages.first { it.code == sourceCode }.name),
                    text = sourceText,
                    output = sourceOutput,
                    placeholder = appText("type_or_speak", language),
                    onTextChange = { sourceText = it; sourceOutput = "" },
                    onMic = { startVoiceInput("A") },
                    onSend = {
                        val outputLanguage = targetCode
                        sourceOutputLanguage = outputLanguage
                        translateTurn(sourceText, sourceCode, outputLanguage) { sourceOutput = it; speakTranslated(it, outputLanguage) }
                    },
                    onSpeak = { speakTranslated(sourceOutput, sourceOutputLanguage) },
                    onCopy = { copyTranslation(sourceOutput) },
                    enabled = !listening,
                    uiLanguage = language
                )
                Icon(Icons.Default.South, contentDescription = appText("translation_direction", language), tint = Accent, modifier = Modifier.align(Alignment.CenterHorizontally))
                ConversationSideCard(
                    title = appText("person_b", language).uppercase() + " · " + (supportedTranslationLanguages.first { it.code == targetCode }.name),
                    text = targetText,
                    output = targetOutput,
                    placeholder = appText("type_or_speak", language),
                    onTextChange = { targetText = it; targetOutput = "" },
                    onMic = { startVoiceInput("B") },
                    onSend = {
                        val outputLanguage = sourceCode
                        targetOutputLanguage = outputLanguage
                        translateTurn(targetText, targetCode, outputLanguage) { targetOutput = it; speakTranslated(it, outputLanguage) }
                    },
                    onSpeak = { speakTranslated(targetOutput, targetOutputLanguage) },
                    onCopy = { copyTranslation(targetOutput) },
                    enabled = !listening,
                    uiLanguage = language
                )
            } else {
                OutlinedTextField(
                    value = sourceText, onValueChange = { sourceText = it; sourceOutput = "" },
                    label = { Text(appText("text_to_translate", language)) }, modifier = Modifier.fillMaxWidth().inputDepth(), minLines = if (compact) 1 else 3, maxLines = if (compact) 2 else 8,
                    textStyle = smartInputTextStyle, colors = smartInputColors(),
                    trailingIcon = {
                        Row {
                            IconButton(onClick = { startVoiceInput("A") }, enabled = !busy && !listening) { Icon(Icons.Default.Mic, contentDescription = appText("speak", language), tint = Accent) }
                            IconButton(onClick = { val outputLanguage = targetCode; sourceOutputLanguage = outputLanguage; translateTurn(sourceText, sourceCode, outputLanguage) { sourceOutput = it } }, enabled = !busy && !listening && sourceText.isNotBlank()) { Icon(Icons.Default.Send, contentDescription = appText("translate_send", language), tint = Accent) }
                        }
                    }
                )
                if (sourceOutput.isNotBlank()) {
                    Text(appText("translation", language), color = Accent, fontWeight = FontWeight.Bold)
                    Text(sourceOutput, color = Color.White, fontSize = 18.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { copyTranslation(sourceOutput) }) { Icon(Icons.Default.ContentCopy, null); Text(" " + appText("ui_copy", language)) }
                        TextButton(onClick = { speakTranslated(sourceOutput, sourceOutputLanguage) }) { Icon(Icons.Default.VolumeUp, null); Text(" " + appText("ui_listen", language)) }
                    }
                }
            }
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth(), color = Accent)
            Text(status, color = if (error) Color(0xFFFF8A80) else Muted, fontSize = if (compact) 9.sp else 12.sp, maxLines = if (compact) 1 else 2)
        }
    }
}

@Composable
private fun LanguagePicker(label: String, code: String, modifier: Modifier = Modifier, uiLanguage: String, enabled: Boolean = true, onSelect: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    var search by remember { mutableStateOf("") }
    Column(modifier) {
        Text(label, color = Muted, fontSize = 11.sp)
        Box {
            OutlinedButton(
                onClick = { expanded = true }, enabled = enabled, modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFFFE1A0)),
                border = androidx.compose.foundation.BorderStroke(1.5.dp, Color(0xFFE5B967)),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(supportedTranslationLanguages.first { it.code == code }.name, maxLines = 1)
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                Column(Modifier.widthIn(min = 220.dp, max = 280.dp).heightIn(max = 420.dp).verticalScroll(rememberScrollState()).padding(8.dp)) {
                    OutlinedTextField(value = search, onValueChange = { search = it }, label = { Text(appText("search_language", uiLanguage)) }, modifier = Modifier.fillMaxWidth().inputDepth(), textStyle = smartInputTextStyle, colors = smartInputColors(), singleLine = true)
                    supportedTranslationLanguages.filter { it.name.contains(search, ignoreCase = true) || it.code.contains(search, ignoreCase = true) }
                        .forEach { language ->
                            DropdownMenuItem(text = { Text(language.name) }, onClick = { onSelect(language.code); expanded = false; search = "" })
                        }
                }
            }
        }
    }
}

@Composable
private fun ConversationSideCard(
    title: String,
    text: String,
    output: String,
    placeholder: String,
    onTextChange: (String) -> Unit,
    onMic: () -> Unit,
    onSend: () -> Unit,
    onSpeak: () -> Unit,
    onCopy: () -> Unit,
    enabled: Boolean,
    uiLanguage: String
) {
    Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF26191B)), shape = RoundedCornerShape(18.dp), elevation = CardDefaults.cardElevation(defaultElevation = 12.dp)) {
        Column(
            Modifier.fillMaxWidth()
                .background(Brush.linearGradient(listOf(Color(0xFF49312D), Color(0xFF28191D), Color(0xFF170F14))))
                .border(1.5.dp, Brush.linearGradient(listOf(Color(0xFFFFE7A8), Color(0xFF9A593D), Color(0xFFFFD27A))), RoundedCornerShape(18.dp))
                .padding(11.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(title, color = Accent, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            OutlinedTextField(
                value = text, onValueChange = onTextChange, label = { Text(placeholder) },
                modifier = Modifier.fillMaxWidth().inputDepth(), minLines = 2, maxLines = 7, enabled = enabled,
                textStyle = smartInputTextStyle, colors = smartInputColors(),
                trailingIcon = {
                    Row {
                        IconButton(onClick = onMic, enabled = enabled) { Icon(Icons.Default.Mic, contentDescription = appText("speak", uiLanguage), tint = Accent) }
                        IconButton(onClick = onSend, enabled = enabled && text.isNotBlank()) { Icon(Icons.Default.Send, contentDescription = appText("translate_send", uiLanguage), tint = Accent) }
                    }
                }
            )
            if (output.isNotBlank()) {
                Text(appText("translation_other_side", uiLanguage), color = Muted, fontSize = 11.sp)
                Text(output, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Medium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = onCopy) { Icon(Icons.Default.ContentCopy, null); Text(" " + appText("ui_copy", uiLanguage)) }
                    TextButton(onClick = onSpeak) { Icon(Icons.Default.VolumeUp, null); Text(" " + appText("ui_listen", uiLanguage)) }
                }
            }
        }
    }
}

@Composable
private fun ToolsScreen(language: String, initialTool: Int = 0, selectedCountryCode: String = "NP") {
    val context = LocalContext.current
    val selectedTool = initialTool.coerceIn(0, 2)
    var amount by remember { mutableStateOf("1") }
    // Keep the selected country independent from its currency code. Multiple countries
    // can share a currency, but each picker must still show the exact chosen country.
    var fromCountry by remember { mutableStateOf("US") }
    var toCountry by remember(selectedCountryCode) { mutableStateOf(selectedCountryCode.uppercase(Locale.ROOT)) }
    var currencies by remember { mutableStateOf<List<String>>(emptyList()) }
    val currencyOptions = remember(currencies, language) { buildFxCurrencyOptions(currencies, language) }
    val fromOption = currencyOptions.firstOrNull { it.countryCode == fromCountry }
    val toOption = currencyOptions.firstOrNull { it.countryCode == toCountry }
    val from = fromOption?.code.orEmpty()
    val to = toOption?.code.orEmpty()
    var loadingCurrencies by remember { mutableStateOf(true) }
    var currencyLoadError by remember { mutableStateOf<String?>(null) }
    var result by remember { mutableStateOf<String?>(null) }
    var convertedAmount by remember { mutableStateOf("") }
    var rateDate by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) {
        loadingCurrencies = true
        currencyLoadError = null
        try {
            val loadedCurrencies = fetchFxCurrencyCodes()
            currencies = loadedCurrencies
            val loadedOptions = buildFxCurrencyOptions(loadedCurrencies, language)
            if (loadedOptions.none { it.countryCode == fromCountry }) {
                fromCountry = loadedOptions.firstOrNull { it.code == "USD" }?.countryCode
                    ?: loadedOptions.firstOrNull()?.countryCode.orEmpty()
            }
            if (loadedOptions.none { it.countryCode == toCountry }) {
                val preferredCurrency = countryDefaultCurrency(selectedCountryCode)
                toCountry = loadedOptions.firstOrNull {
                    it.countryCode == selectedCountryCode.uppercase(Locale.ROOT)
                }?.countryCode ?: loadedOptions.firstOrNull { it.code == preferredCurrency }?.countryCode
                    ?: loadedOptions.firstOrNull { it.code == "NPR" }?.countryCode
                    ?: loadedOptions.firstOrNull()?.countryCode.orEmpty()
            }
        } catch (e: Exception) {
            currencyLoadError = e.message ?: "Could not load worldwide currency codes. Check internet and tap refresh by reopening this screen."
        } finally {
            loadingCurrencies = false
        }
    }
    // Convert automatically while the user types; the rate cache avoids a request per keystroke.
    LaunchedEffect(amount, from, to, currencies) {
        val parsedAmount = amount.trim().replace(",", "").toDoubleOrNull()
        if (parsedAmount == null || !parsedAmount.isFinite() || parsedAmount < 0.0 ||
            from !in currencies || to !in currencies) {
            result = null
            convertedAmount = ""
            rateDate = ""
            return@LaunchedEffect
        }
        delay(350)
        loading = true
        error = null
        try {
            val quote = fetchFxQuote(from, to)
            val converted = parsedAmount * quote.rate
            val fromLabel = fromOption?.displayName() ?: from
            val toLabel = toOption?.displayName() ?: to
            convertedAmount = "%.2f".format(Locale.US, converted)
            result = "${"%.2f".format(Locale.US, parsedAmount)} $fromLabel = ${"%.2f".format(Locale.US, converted)} $toLabel"
            rateDate = "1 $from = ${"%.6f".format(Locale.US, quote.rate)} $to · ${quote.date}"
        } catch (e: Exception) {
            error = e.message ?: "Could not load exchange rates. Check your internet connection."
            result = null
            convertedAmount = ""
        } finally {
            loading = false
        }
    }
    // Each feature opens directly from its Home app icon; no duplicate feature strip here.
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        when (selectedTool) {
            0 -> DirectionFinderCard(language, selectedCountryCode)
            1 -> Card(
                Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Panel),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("WORLD CURRENCY CHECKER", color = Accent, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    OutlinedTextField(
                        value = amount,
                        onValueChange = { amount = it; error = null },
                        label = { Text("Amount · ${fromOption?.displayName() ?: from.ifBlank { "…" }}") },
                        modifier = Modifier.fillMaxWidth().height(54.dp).inputDepth(),
                        textStyle = smartInputTextStyle,
                        colors = smartInputColors(),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = convertedAmount,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Converted amount · ${toOption?.displayName() ?: to.ifBlank { "…" }}") },
                        placeholder = { Text(if (loading) "Converting…" else "Converted amount appears here") },
                        modifier = Modifier.fillMaxWidth().height(54.dp),
                        textStyle = smartInputTextStyle,
                        colors = smartInputColors(),
                        singleLine = true
                    )
                    if (currencies.isEmpty() && loadingCurrencies) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                            Text("Loading worldwide currency list…", color = Muted, fontSize = 12.sp)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) {
                            FxCurrencyPicker(appText("from", language), fromCountry, currencyOptions, currencyOptions.isNotEmpty()) {
                                fromCountry = it; result = null; error = null
                            }
                        }
                        IconButton(
                            onClick = { val previous = fromCountry; fromCountry = toCountry; toCountry = previous; result = null; error = null },
                            enabled = currencies.isNotEmpty()
                        ) { Icon(Icons.Default.SwapHoriz, contentDescription = appText("swap", language), tint = Accent) }
                        Box(Modifier.weight(1f)) {
                            FxCurrencyPicker(appText("to", language), toCountry, currencyOptions, currencyOptions.isNotEmpty()) {
                                toCountry = it; result = null; error = null
                            }
                        }
                    }
                    Text(
                        if (loading) "Getting latest exchange rate…" else "Converted amount updates automatically as you type.",
                        color = Muted,
                        fontSize = 11.sp
                    )
                    if (currencies.isNotEmpty()) {
                        Text("${currencies.size} currencies available · Popular first, then A–Z", color = Muted, fontSize = 11.sp)
                    }
                    result?.let { Text(it, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold) }
                    if (rateDate.isNotBlank() && result != null) Text(rateDate, color = Muted, fontSize = 11.sp)
                    if (loadingCurrencies) Text("Connecting to live exchange-rate service…", color = Muted, fontSize = 11.sp)
                    currencyLoadError?.let { Text(it, color = Color(0xFFFF8A80), fontSize = 12.sp) }
                    error?.let { Text(it, color = Color(0xFFFF8A80), fontSize = 12.sp) }
                }
            }
            else -> TranslatorCard(language, compact = false)
        }
    }
}

@Composable
private fun ClockStyleThumbnail(spec: ClockModelSpec) {
    val accent = Color.hsv((spec.layoutCode * 47f) % 360f, .68f, .98f)
    Canvas(Modifier.size(40.dp)) {
        val center = androidx.compose.ui.geometry.Offset(size.width / 2f, size.height / 2f)
        val radius = size.minDimension * .43f
        drawCircle(Color(0xFF080D17), radius, center)
        drawCircle(accent.copy(alpha = .85f), radius, center,
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.dp.toPx()))
        val rings = spec.ringCount.coerceIn(2, 6)
        for (i in 0 until rings) {
            drawCircle(accent.copy(alpha = .22f + (i % 2) * .12f), radius * (.82f - i * .09f), center,
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.dp.toPx()))
        }
        val teeth = spec.gearCount.coerceIn(6, 24)
        for (i in 0 until teeth) {
            val a = Math.PI * 2.0 * i / teeth
            val r1 = radius * .84f
            val r2 = radius * .96f
            drawLine(accent, center + androidx.compose.ui.geometry.Offset(kotlin.math.cos(a).toFloat() * r1, kotlin.math.sin(a).toFloat() * r1),
                center + androidx.compose.ui.geometry.Offset(kotlin.math.cos(a).toFloat() * r2, kotlin.math.sin(a).toFloat() * r2),
                strokeWidth = 1.dp.toPx())
        }
        val orbits = spec.orbitCount.coerceIn(1, 7)
        for (i in 0 until orbits) {
            val a = Math.PI * 2.0 * i / orbits + spec.motionProfile * .1
            val p = center + androidx.compose.ui.geometry.Offset(kotlin.math.cos(a).toFloat() * radius * .48f,
                kotlin.math.sin(a).toFloat() * radius * .48f)
            drawCircle(if (i % 2 == 0) accent else Color.White, radius * .045f, p)
        }
        drawLine(Color.White, center, center + androidx.compose.ui.geometry.Offset(0f, -radius * .48f), 1.4.dp.toPx())
        drawLine(accent, center, center + androidx.compose.ui.geometry.Offset(radius * .34f, radius * .18f), 1.2.dp.toPx())
        drawCircle(Color.White, radius * .07f, center)
    }
}

@Composable
private fun InteractiveClockWallpaperPreview(
    photoUri: Uri?,
    style: String,
    now: java.time.LocalDateTime,
    clockX: Float,
    clockY: Float,
    clockScale: Float,
    photoEditMode: Boolean,
    gestureTarget: String,
    photoZoom: Float,
    photoPanX: Float,
    photoPanY: Float,
    onPhotoTransform: (Float, Float, Float) -> Unit,
    onLongPressToEdit: () -> Unit,
    onTransform: (Float, Float, Float) -> Unit
) {
    val latestX by rememberUpdatedState(clockX)
    val latestY by rememberUpdatedState(clockY)
    val latestScale by rememberUpdatedState(clockScale)
    val latestGestureTarget by rememberUpdatedState(gestureTarget)
    val latestPhotoZoom by rememberUpdatedState(photoZoom)
    val latestPhotoPanX by rememberUpdatedState(photoPanX)
    val latestPhotoPanY by rememberUpdatedState(photoPanY)
    val latestPhotoTransform by rememberUpdatedState(onPhotoTransform)
    val latestTransform by rememberUpdatedState(onTransform)
    val latestLongPress by rememberUpdatedState(onLongPressToEdit)
    val modelSpec = remember(style) {
        ClockModelCatalog.models.firstOrNull { it.id == style } ?: ClockModelCatalog.models.first()
    }
    var previewSize by remember { mutableStateOf(androidx.compose.ui.unit.IntSize.Zero) }
    val styleIndex = modelSpec.layoutCode
    val silver = style in setOf("SILVER", "PLATINUM", "ICE", "ARCTIC", "PEARL")
    val rose = style in setOf("ROSE", "COPPER", "BRONZE")
    val metal = when {
        silver -> Color(0xFFDCE8F2)
        rose -> Color(0xFFE9A28F)
        style.startsWith("CRIMSON") || style == "RUBY" -> Color(0xFFFF7188)
        style.startsWith("JADE") || style.startsWith("MINT") || style == "EMERALD" -> Color(0xFF83E6B2)
        style.startsWith("VIOLET") || style == "AMETHYST" -> Color(0xFFC49AFF)
        else -> Color.hsv((styleIndex * 47f) % 360f, .62f, .96f)
    }
    Box(
        Modifier.fillMaxWidth().height(420.dp)
            .onSizeChanged { previewSize = it }
            .clip(RoundedCornerShape(22.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF101A2B), Color(0xFF050811))))
            .pointerInput(photoEditMode) {
                if (photoEditMode) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        if (latestGestureTarget == "PHOTO" && photoUri != null) {
                            latestPhotoTransform(
                                (latestPhotoZoom * zoom).coerceIn(1f, 4f),
                                (latestPhotoPanX + pan.x / size.width.coerceAtLeast(1)).coerceIn(-1.5f, 1.5f),
                                (latestPhotoPanY + pan.y / size.height.coerceAtLeast(1)).coerceIn(-1.5f, 1.5f)
                            )
                        } else {
                            val nextScale = (latestScale * zoom).coerceIn(0.45f, 1.35f)
                            val minDimension = minOf(size.width, size.height).toFloat()
                            val edgeX = (0.235f * 1.08f * nextScale * minDimension /
                                size.width.coerceAtLeast(1) + 0.015f).coerceAtMost(0.48f)
                            val edgeY = (0.235f * 1.08f * nextScale * minDimension /
                                size.height.coerceAtLeast(1) + 0.015f).coerceAtMost(0.48f)
                            latestTransform(
                                (latestX + pan.x / size.width.coerceAtLeast(1)).coerceIn(edgeX, 1f - edgeX),
                                (latestY + pan.y / size.height.coerceAtLeast(1)).coerceIn(edgeY, 1f - edgeY),
                                nextScale
                            )
                        }
                    }
                } else {
                    detectTapGestures(onLongPress = { latestLongPress() })
                }
            }
    ) {
        if (photoUri != null) {
            AsyncImage(
                model = photoUri,
                contentDescription = "Wallpaper photo preview",
                modifier = Modifier.fillMaxSize().graphicsLayer {
                    scaleX = photoZoom
                    scaleY = photoZoom
                    translationX = photoPanX * previewSize.width
                    translationY = photoPanY * previewSize.height
                },
                contentScale = ContentScale.Crop
            )
            Box(Modifier.fillMaxSize().background(Color(0x66040A15)))
        } else {
            Box(
                Modifier.fillMaxSize().background(
                    Brush.radialGradient(
                        listOf(Color(0xFF263B59), Color(0xFF111C30), Color(0xFF050811))
                    )
                )
            )
        }
        Canvas(Modifier.fillMaxSize()) {
            val cx = size.width * clockX
            val cy = size.height * clockY
            val radius = minOf(size.width * 0.235f, size.height * 0.235f) * clockScale
            val center = androidx.compose.ui.geometry.Offset(cx, cy)
            drawCircle(
                brush = Brush.radialGradient(listOf(metal.copy(alpha = .42f), Color.Transparent), center, radius * 1.55f),
                radius = radius * 1.55f,
                center = center
            )
            drawCircle(Brush.radialGradient(listOf(Color(0xFFFFF2C9), metal, Color(0xFF4C3420))), radius * 1.06f, center)
            drawCircle(Color(0xFF080D17), radius * 1.005f, center)
            drawCircle(Brush.radialGradient(listOf(Color(0xFF68788C), Color(0xFF202B3C), Color(0xFF070B12))), radius * .975f, center)
            drawCircle(Color(0xFF101827), radius * .91f, center)
            drawCircle(Brush.radialGradient(listOf(Color(0xFF34445A), Color(0xFF111A29), Color(0xFF070C15))), radius * .875f, center)
            for (ring in listOf(.99f, .94f, .88f, .82f)) {
                drawCircle(metal.copy(alpha = if (ring == .94f) .8f else .36f), radius * ring, center,
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = if (ring == .94f) 2.2.dp.toPx() else 1.dp.toPx()))
            }
            // The wallpaper editor uses the same catalogue ID as the 3D renderer.
            // These model-specific bezels, orbits and gear teeth make all 200
            // selected photo-overlay clocks visibly different in the editor too.
            for (ringIndex in 0 until modelSpec.ringCount.coerceIn(2, 6)) {
                val ringRadius = .97f - ringIndex * .052f
                drawCircle(
                    metal.copy(alpha = .18f + (ringIndex % 2) * .12f),
                    radius * ringRadius, center,
                    style = androidx.compose.ui.graphics.drawscope.Stroke(
                        width = (1.1f + (modelSpec.layoutCode + ringIndex) % 3).dp.toPx()
                    )
                )
            }
            val orbitCount = modelSpec.orbitCount.coerceIn(1, 7)
            for (i in 0 until orbitCount) {
                val angle = Math.PI * 2.0 * i / orbitCount + modelSpec.motionProfile * .11
                val orbitRadius = radius * (.36f + (i % 3) * .055f)
                val point = androidx.compose.ui.geometry.Offset(
                    cx + kotlin.math.cos(angle).toFloat() * orbitRadius,
                    cy + kotlin.math.sin(angle).toFloat() * orbitRadius
                )
                drawCircle(metal.copy(alpha = .8f), radius * (.018f + (modelSpec.layoutCode % 4) * .002f), point)
            }
            val toothCount = modelSpec.gearCount.coerceIn(6, 24)
            for (tooth in 0 until toothCount) {
                val angle = Math.PI * 2.0 * tooth / toothCount
                val inner = radius * (.88f - (modelSpec.layoutCode % 3) * .012f)
                val outer = radius * .94f
                drawLine(
                    metal.copy(alpha = .82f),
                    androidx.compose.ui.geometry.Offset(cx + kotlin.math.cos(angle).toFloat() * inner, cy + kotlin.math.sin(angle).toFloat() * inner),
                    androidx.compose.ui.geometry.Offset(cx + kotlin.math.cos(angle).toFloat() * outer, cy + kotlin.math.sin(angle).toFloat() * outer),
                    strokeWidth = (1.0f + (modelSpec.layoutCode % 3) * .45f).dp.toPx()
                )
            }
            for (i in 0 until 96) {
                val a = Math.PI * i / 48.0 - Math.PI / 2.0
                val r1 = radius * .25f
                val r2 = radius * if (i % 4 == 0) .79f else .73f
                drawLine(
                    metal.copy(alpha = if (i % 4 == 0) .17f else .07f),
                    androidx.compose.ui.geometry.Offset(cx + kotlin.math.cos(a).toFloat() * r1, cy + kotlin.math.sin(a).toFloat() * r1),
                    androidx.compose.ui.geometry.Offset(cx + kotlin.math.cos(a).toFloat() * r2, cy + kotlin.math.sin(a).toFloat() * r2),
                    strokeWidth = if (i % 4 == 0) 1.2.dp.toPx() else .6.dp.toPx()
                )
            }
            for (i in 0 until 60) {
                val a = Math.PI * i / 30.0 - Math.PI / 2.0
                val outer = radius * .84f
                val inner = radius * if (i % 5 == 0) .75f else .80f
                drawLine(
                    if (i % 5 == 0) metal else Color.White.copy(alpha = .55f),
                    androidx.compose.ui.geometry.Offset(cx + kotlin.math.cos(a).toFloat() * inner, cy + kotlin.math.sin(a).toFloat() * inner),
                    androidx.compose.ui.geometry.Offset(cx + kotlin.math.cos(a).toFloat() * outer, cy + kotlin.math.sin(a).toFloat() * outer),
                    strokeWidth = if (i % 5 == 0) 2.4.dp.toPx() else .9.dp.toPx()
                )
            }
            val native = drawContext.canvas.nativeCanvas
            val numeral = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.WHITE
                textAlign = android.graphics.Paint.Align.CENTER
                textSize = radius * .115f
                typeface = android.graphics.Typeface.create("serif", android.graphics.Typeface.BOLD)
                setShadowLayer(radius * .015f, 0f, radius * .008f, android.graphics.Color.BLACK)
            }
            for (n in 1..12) {
                val a = Math.PI * n / 6.0 - Math.PI / 2.0
                native.drawText(n.toString(), cx + kotlin.math.cos(a).toFloat() * radius * .64f,
                    cy + kotlin.math.sin(a).toFloat() * radius * .64f + numeral.textSize * .34f, numeral)
            }
            val dateBox = android.graphics.RectF(cx - radius * .22f, cy + radius * .68f, cx + radius * .22f, cy + radius * .79f)
            val datePaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.rgb(8, 13, 22)
                this.style = android.graphics.Paint.Style.FILL
            }
            native.drawRoundRect(dateBox, radius * .025f, radius * .025f, datePaint)
            datePaint.color = metal.copy(alpha = .9f).toArgb()
            datePaint.style = android.graphics.Paint.Style.STROKE
            datePaint.strokeWidth = radius * .006f
            native.drawRoundRect(dateBox, radius * .025f, radius * .025f, datePaint)
            datePaint.style = android.graphics.Paint.Style.FILL
            datePaint.color = android.graphics.Color.WHITE
            datePaint.textAlign = android.graphics.Paint.Align.CENTER
            datePaint.textSize = radius * .052f
            native.drawText(now.format(java.time.format.DateTimeFormatter.ofPattern("dd MMM")), cx, cy + radius * .755f, datePaint)
            fun hand(value: Float, max: Float, length: Float, width: Float, color: Color) {
                val angle = value / max * (2.0 * Math.PI) - Math.PI / 2.0
                val end = androidx.compose.ui.geometry.Offset(cx + kotlin.math.cos(angle).toFloat() * radius * length,
                    cy + kotlin.math.sin(angle).toFloat() * radius * length)
                drawLine(Color.Black.copy(alpha = .75f), center + androidx.compose.ui.geometry.Offset(2.dp.toPx(), 2.dp.toPx()),
                    end + androidx.compose.ui.geometry.Offset(2.dp.toPx(), 2.dp.toPx()), width * 1.8f, cap = androidx.compose.ui.graphics.StrokeCap.Round)
                drawLine(color, center, end, width, cap = androidx.compose.ui.graphics.StrokeCap.Round)
                drawLine(Color.White.copy(alpha = .62f), center, end, maxOf(1f, width * .14f), cap = androidx.compose.ui.graphics.StrokeCap.Round)
            }
            hand(now.hour % 12 + now.minute / 60f, 12f, .48f, radius * .045f, metal)
            hand(now.minute + now.second / 60f, 60f, .67f, radius * .026f, Color(0xFFFFE9B0))
            hand(now.second.toFloat(), 60f, .76f, radius * .009f, Color(0xFFFF6D61))
            drawCircle(Brush.radialGradient(listOf(Color.White, metal, Color(0xFF493018))), radius * .065f, center)
            drawCircle(Color(0xFF0B111C), radius * .022f, center)
            // Small faceted crystal markers at the four cardinal points.
            for (i in 0 until 12) {
                val a = Math.PI * i / 6.0 - Math.PI / 2.0
                val x = cx + kotlin.math.cos(a).toFloat() * radius * 1.025f
                val y = cy + kotlin.math.sin(a).toFloat() * radius * 1.025f
                drawCircle(if (i % 3 == 0) Color.White else metal, radius * if (i % 3 == 0) .018f else .011f,
                    androidx.compose.ui.geometry.Offset(x, y))
            }
        }
    }
}
