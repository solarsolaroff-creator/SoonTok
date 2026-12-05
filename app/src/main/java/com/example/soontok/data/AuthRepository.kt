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

    suspend fun signUpEmail(email: String, password: String, usernameInput: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            if (backendConfigured()) return@runCatching signUpBackend(email, password, usernameInput)
            error("Регистрация не настроена. Настрой бэкенд (SOONTOK_BACKEND_URL) или войди через TikTok.")
        }
    }

    suspend fun signInEmail(email: String, password: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            if (backendConfigured()) return@runCatching signInBackend(email, password)
            error("Вход по email не настроен. Настрой бэкенд (SOONTOK_BACKEND_URL) или войди через TikTok.")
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
        runCatching { error("Вход по телефону пока не настроен. Используй email или TikTok.") }
    }

    fun logout() {
        accessToken = null
        userId = null
        userEmail = null
        username = null
        persist()
    }

    fun signOut() = logout()

    suspend fun signInWithTikTokCode(code: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            if (!backendConfigured()) error("Для входа через TikTok нужен настроенный бэкенд (SOONTOK_BACKEND_URL).")
            val body = JSONObject().put("code", code).put("redirect_uri", BuildConfig.TIKTOK_REDIRECT_URI)
                .toString().toRequestBody(jsonType)
            val b = Request.Builder().url("$backendBase/v1/auth/tiktok").post(body).header("Content-Type", "application/json")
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
            }
            username = newUsername
            persist()
        }
    }

    suspend fun updatePassword(newPassword: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            if (newPassword.length < 6) error("Пароль слишком короткий (мин. 6 символов)")
            if (backendConfigured()) {
                val body = JSONObject().put("password", newPassword).toString().toRequestBody(jsonType)
                val b = Request.Builder().url("$backendBase/v1/auth/password").put(body).header("Content-Type", "application/json")
                if (backendKey.isNotBlank()) b.header("X-API-Key", backendKey)
                val token = accessToken
                if (!token.isNullOrBlank()) b.header("Authorization", "Bearer $token")
                client.newCall(b.build()).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) error(parseError(raw))
                }
                return@runCatching
            }
            error("Смена пароля доступна только при настроенном бэкенде")
        }
    }


    private fun parseError(raw: String): String = runCatching {
        val j = JSONObject(raw)
        j.optString("error").ifBlank { j.optString("msg").ifBlank { raw.take(200) } }
    }.getOrDefault(raw.take(200))
}
