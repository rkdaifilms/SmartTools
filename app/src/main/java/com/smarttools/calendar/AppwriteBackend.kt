package com.smarttools.calendar

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Small Appwrite REST client for Smart Tool.
 *
 * Uses the public project ID only. Never put an Appwrite API key in the Android app.
 * Session cookies are returned to the caller so the app can store them using its
 * existing secure session strategy when authentication is wired into the UI.
 */
object AppwriteBackend {
    const val ENDPOINT = "https://sgp.cloud.appwrite.io/v1"
    const val PROJECT_ID = "super-coding-ai"
    const val DATABASE_ID = "smart-tool"
    const val USER_PROFILES_COLLECTION_ID = "user-profiles"
    const val USER_SETTINGS_COLLECTION_ID = "user-settings"

    data class AnonymousSession(
        val userId: String,
        val sessionCookie: String,
        val response: JSONObject
    )

    suspend fun checkHealth(): JSONObject = request(
        method = "GET",
        path = "/health"
    )

    suspend fun createAnonymousSession(): AnonymousSession {
        val result = requestWithHeaders(
            method = "POST",
            path = "/account/sessions/anonymous",
            body = JSONObject()
        )
        val userId = result.body.optString("$id")
        require(userId.isNotBlank()) { "Appwrite did not return a user ID." }
        require(result.cookie.isNotBlank()) { "Appwrite did not return a session cookie." }
        return AnonymousSession(userId, result.cookie, result.body)
    }

    suspend fun getCurrentAccount(sessionCookie: String): JSONObject {
        require(sessionCookie.isNotBlank()) { "A valid Appwrite session is required." }
        return request(
            method = "GET",
            path = "/account",
            sessionCookie = sessionCookie
        )
    }

    suspend fun createUserProfile(
        sessionCookie: String,
        userId: String,
        displayName: String?,
        countryCode: String?
    ): JSONObject {
        val data = JSONObject().put("user_id", userId)
        if (!displayName.isNullOrBlank()) data.put("display_name", displayName)
        if (!countryCode.isNullOrBlank()) data.put("country_code", countryCode)
        val permissions = JSONArray()
            .put("read(\"user:$userId\")")
            .put("update(\"user:$userId\")")
            .put("delete(\"user:$userId\")")
        return createDocument(
            collectionId = USER_PROFILES_COLLECTION_ID,
            sessionCookie = sessionCookie,
            data = data,
            permissions = permissions
        )
    }

    suspend fun saveUserSettings(
        sessionCookie: String,
        userId: String,
        settingsJson: String
    ): JSONObject {
        require(settingsJson.length <= 20000) { "Settings payload exceeds the configured limit." }
        val data = JSONObject()
            .put("user_id", userId)
            .put("settings_json", settingsJson)
        val permissions = JSONArray()
            .put("read(\"user:$userId\")")
            .put("update(\"user:$userId\")")
            .put("delete(\"user:$userId\")")
        return createDocument(
            collectionId = USER_SETTINGS_COLLECTION_ID,
            sessionCookie = sessionCookie,
            data = data,
            permissions = permissions
        )
    }

    private data class HttpResult(val body: JSONObject, val cookie: String)

    private suspend fun createDocument(
        collectionId: String,
        sessionCookie: String,
        data: JSONObject,
        permissions: JSONArray
    ): JSONObject {
        val payload = JSONObject()
            .put("documentId", "unique()")
            .put("data", data)
            .put("permissions", permissions)
        return request(
            method = "POST",
            path = "/databases/$DATABASE_ID/collections/${encode(collectionId)}/documents",
            body = payload,
            sessionCookie = sessionCookie
        )
    }

    private suspend fun request(
        method: String,
        path: String,
        body: JSONObject? = null,
        sessionCookie: String? = null
    ): JSONObject = requestWithHeaders(method, path, body, sessionCookie).body

    private suspend fun requestWithHeaders(
        method: String,
        path: String,
        body: JSONObject? = null,
        sessionCookie: String? = null
    ): HttpResult = withContext(Dispatchers.IO) {
        val connection = (URL(ENDPOINT + path).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 12000
            readTimeout = 12000
            setRequestProperty("X-Appwrite-Project", PROJECT_ID)
            setRequestProperty("Accept", "application/json")
            if (!sessionCookie.isNullOrBlank()) {
                setRequestProperty("Cookie", sessionCookie)
            }
            if (body != null) {
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
            }
        }
        try {
            if (body != null) {
                OutputStreamWriter(connection.outputStream, Charsets.UTF_8).use {
                    it.write(body.toString())
                }
            }
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val responseText = stream?.let { input ->
                BufferedReader(InputStreamReader(input, Charsets.UTF_8)).use { it.readText() }
            }.orEmpty()
            val response = if (responseText.isBlank()) JSONObject() else JSONObject(responseText)
            if (status !in 200..299) {
                val message = response.optString("message").ifBlank { "HTTP $status" }
                throw IllegalStateException("Appwrite request failed: $message")
            }
            val cookie = connection.headerFields
                ?.filterKeys { it.equals("Set-Cookie", ignoreCase = true) }
                ?.values?.flatten()
                ?.mapNotNull { it.substringBefore(';').takeIf(String::isNotBlank) }
                ?.joinToString("; ")
                .orEmpty()
            HttpResult(response, cookie)
        } finally {
            connection.disconnect()
        }
    }

    private fun encode(value: String): String =
        URLEncoder.encode(value, "UTF-8").replace("+", "%20")
}
