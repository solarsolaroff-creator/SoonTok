package com.example.soontok.data

import android.content.Context
import com.example.soontok.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

object AuthRepository {
    private val client = OkHttpClient.Builder().callTimeout(20, TimeUnit.SECONDS).build()
    private val firebaseApiKey get() = BuildConfig.FIREBASE_WEB_API_KEY.trim()
    private val firebaseProjectId get() = BuildConfig.FIREBASE_PROJECT_ID.trim()
    private val backendBase get() = BuildConfig.SOONTOK_BACKEND_URL.trim().removeSuffix("/")
    private val backendKey get() = BuildConfig.SOONTOK_API_KEY.trim()
    private val jsonType = "application/json".toMediaType()

    private const val PREFS = "soontok_auth"
    private const val K_TOKEN = "token"
    private const val K_USER_ID = "user_id"
    private const val K_EMAIL = "email"
    private const val K_USERNAME = "username"
    @Volatile private var appContext: Context? = null

    @Volatile var accessToken: String? = null
    @Volatile var userId: String? = null
    @Volatile var userEmail: String? = null
    @Volatile var username: String? = null

    val pendingTikTokCode = MutableStateFlow<String?>(null)

    fun init(context: Context) {
        appContext = context.applicationContext
        val p = prefs() ?: return
        accessToken = p.getString(K_TOKEN, null)
        userId = p.getString(K_USER_ID, null)
        userEmail = p.getString(K_EMAIL, null)
        username = p.getString(K_USERNAME, null)
    }

    private fun prefs() = appContext?.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private fun persist() {
        prefs()?.edit()
            ?.putString(K_TOKEN, accessToken)
            ?.putString(K_USER_ID, userId)
            ?.putString(K_EMAIL, userEmail)
            ?.putString(K_USERNAME, username)
            ?.apply()
    }

    fun isLoggedIn() = !accessToken.isNullOrBlank()
    private fun backendConfigured() = backendBase.isNotBlank() && !backendBase.contains("127.0.0.1") && !backendBase.contains("localhost")
    private fun firebaseConfigured() = firebaseApiKey.isNotBlank()

    suspend fun signUpEmail(email: String, password: String, usernameInput: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            if (backendConfigured()) return@runCatching signUpBackend(email, password, usernameInput)
            ensureFirebaseConfigured()
            val body = JSONObject().put("email", email).put("password", password).put("returnSecureToken", true)
                .toString().toRequestBody(jsonType)
            val req = Request.Builder()
                .url("https://identitytoolkit.googleapis.com/v1/accounts:signUp?key=$firebaseApiKey")
                .post(body).header("Content-Type", "application/json").build()
            client.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error(parseFirebaseError(raw))
                val json = JSONObject(raw)
                accessToken = json.optString("idToken").takeIf { it.isNotBlank() }
                userId = json.optString("localId")
                userEmail = json.optString("email").ifBlank { email }
                username = usernameInput
            }
            // Сохраняем username в Firestore профиле (best-effort)
            runCatching { upsertProfile(usernameInput) }
            persist()
        }
    }

    suspend fun signInEmail(email: String, password: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            if (backendConfigured()) return@runCatching signInBackend(email, password)
            ensureFirebaseConfigured()
            val body = JSONObject().put("email", email).put("password", password).put("returnSecureToken", true)
                .toString().toRequestBody(jsonType)
            val req = Request.Builder()
                .url("https://identitytoolkit.googleapis.com/v1/accounts:signInWithPassword?key=$firebaseApiKey")
                .post(body).header("Content-Type", "application/json").build()
            client.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error(parseFirebaseError(raw))
                val json = JSONObject(raw)
                accessToken = json.optString("idToken").takeIf { it.isNotBlank() }
                userId = json.optString("localId")
                userEmail = json.optString("email").ifBlank { email }
            }
            runCatching { loadProfile() }
            persist()
        }
    }

    private fun signUpBackend(email: String, password: String, usernameInput: String) {
        val body = JSONObject().put("email", email).put("password", password).put("username", usernameInput)
            .toString().toRequestBody(jsonType)
        val b = Request.Builder().url("$backendBase/v1/auth/register").post(body).header("Content-Type", "application/json")
        if (backendKey.isNotBlank()) b.header("X-API-Key", backendKey)
        client.newCall(b.build()).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) error(parseError(raw))
            val json = JSONObject(raw)
            accessToken = json.optString("token").takeIf { it.isNotBlank() }
            val user = json.optJSONObject("user")
            userId = user?.optString("id")
            userEmail = user?.optString("email")
            username = user?.optString("username")
        }
        persist()
    }

    private fun signInBackend(email: String, password: String) {
        val body = JSONObject().put("email", email).put("password", password).toString().toRequestBody(jsonType)
        val b = Request.Builder().url("$backendBase/v1/auth/login").post(body).header("Content-Type", "application/json")
        if (backendKey.isNotBlank()) b.header("X-API-Key", backendKey)
        client.newCall(b.build()).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) error(parseError(raw))
            val json = JSONObject(raw)
            accessToken = json.optString("token").takeIf { it.isNotBlank() }
            val user = json.optJSONObject("user")
            userId = user?.optString("id")
            userEmail = user?.optString("email")
            username = user?.optString("username")
        }
        persist()
    }

    suspend fun signInPhoneOtp(phone: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching { error("Вход по телефону через Firebase пока не настроен. Используй email.") }
    }

    fun logout() {
        accessToken = null
        userId = null
        userEmail = null
        username = null
        persist()
    }

    suspend fun updateProfile(newUsername: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            if (backendConfigured()) {
                val body = JSONObject().put("username", newUsername).toString().toRequestBody(jsonType)
                val b = Request.Builder().url("$backendBase/v1/auth/profile").put(body).header("Content-Type", "application/json")
                if (backendKey.isNotBlank()) b.header("X-API-Key", backendKey)
                val token = accessToken
                if (!token.isNullOrBlank()) b.header("Authorization", "Bearer $token")
                client.newCall(b.build()).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) error(parseError(raw))
                }
            } else {
                runCatching { upsertProfile(newUsername) }
            }
            username = newUsername
            persist()
        }
    }

    private fun upsertProfile(name: String) {
        val uid = userId ?: return
        if (firebaseProjectId.isBlank()) return
        val token = accessToken ?: return
        val body = JSONObject().put("fields", JSONObject()
            .put("username", fsString(name))
            .put("email", fsString(userEmail.orEmpty()))
        ).toString().toRequestBody(jsonType)
        val req = Request.Builder()
            .url("https://firestore.googleapis.com/v1/projects/$firebaseProjectId/databases/(default)/documents/profiles/$uid")
            .patch(body)
            .header("Authorization", "Bearer $token")
            .header("Content-Type", "application/json")
            .build()
        client.newCall(req).execute().close()
    }

    private fun loadProfile() {
        val uid = userId ?: return
        if (firebaseProjectId.isBlank()) return
        val token = accessToken ?: return
        val req = Request.Builder()
            .url("https://firestore.googleapis.com/v1/projects/$firebaseProjectId/databases/(default)/documents/profiles/$uid")
            .get().header("Authorization", "Bearer $token").build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return
            val raw = resp.body?.string().orEmpty()
            val fields = JSONObject(raw).optJSONObject("fields") ?: return
            val name = fields.optJSONObject("username")?.optString("stringValue").orEmpty()
            if (name.isNotBlank()) username = name
        }
    }

    private fun fsString(v: String) = JSONObject().put("stringValue", v)

    private fun ensureFirebaseConfigured() {
        if (!firebaseConfigured()) error("Firebase не настроен (FIREBASE_WEB_API_KEY / FIREBASE_PROJECT_ID).")
    }

    private fun parseFirebaseError(raw: String): String = runCatching {
        JSONObject(raw).optJSONObject("error")?.optString("message")?.ifBlank { raw.take(200) } ?: raw.take(200)
    }.getOrDefault(raw.take(200))

    private fun parseError(raw: String): String = runCatching {
        val j = JSONObject(raw)
        j.optString("error").ifBlank { j.optString("msg").ifBlank { raw.take(200) } }
    }.getOrDefault(raw.take(200))
}
