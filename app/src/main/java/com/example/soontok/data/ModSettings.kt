package com.example.soontok.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

object ModSettings {
    private const val PREFS = "soontok_mod_settings"
    private const val KEY_TIKTOK_SESSION = "tiktok_session_id"
    private const val KEY_TIKTOK_USERNAME = "tiktok_username"
    private const val KEY_TIKTOK_AVATAR = "tiktok_avatar"
    private const val KEY_VISUAL_VERIFIED = "visual_verified_users"
    private const val KEY_UI_STYLE = "ui_style"
    private const val KEY_FOLLOWED_USERS = "followed_users"
    private const val KEY_WEB_PROXY = "web_proxy"

    fun init(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        tiktokSessionId = prefs.getString(KEY_TIKTOK_SESSION, "") ?: ""
        tiktokUsername = prefs.getString(KEY_TIKTOK_USERNAME, "") ?: ""
        tiktokAvatarUrl = prefs.getString(KEY_TIKTOK_AVATAR, "") ?: ""
        useTikTokSession = tiktokSessionId.isNotBlank()
        visualVerifiedUsers = prefs.getStringSet(KEY_VISUAL_VERIFIED, emptySet())?.toSet() ?: emptySet()
        followedUsers = prefs.getStringSet(KEY_FOLLOWED_USERS, emptySet())?.toSet() ?: emptySet()
        uiStyle = prefs.getString(KEY_UI_STYLE, "m3_dynamic") ?: "m3_dynamic"
        webProxy = prefs.getString(KEY_WEB_PROXY, "") ?: ""
    }

    fun saveTikTokSession(context: Context, value: String, username: String = "", avatarUrl: String = "") {
        tiktokSessionId = value.trim()
        tiktokUsername = if (tiktokSessionId.isBlank()) "" else username.trim().ifBlank { tiktokUsername }
        tiktokAvatarUrl = if (tiktokSessionId.isBlank()) "" else avatarUrl.trim().ifBlank { tiktokAvatarUrl }
        if (tiktokSessionId.isBlank()) { tiktokUsername = ""; tiktokAvatarUrl = "" }
        useTikTokSession = tiktokSessionId.isNotBlank()
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_TIKTOK_SESSION, tiktokSessionId)
            .putString(KEY_TIKTOK_USERNAME, tiktokUsername)
            .putString(KEY_TIKTOK_AVATAR, tiktokAvatarUrl)
            .apply()
    }

    var visualVerifiedUsers by mutableStateOf<Set<String>>(emptySet())
    var followedUsers by mutableStateOf<Set<String>>(emptySet())
    var uiStyle by mutableStateOf("m3_dynamic")
    var webProxy by mutableStateOf("")

    fun saveWebProxy(context: Context, value: String) {
        webProxy = value.trim()
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_WEB_PROXY, webProxy).apply()
    }

    fun saveUiStyle(context: Context, value: String) {
        uiStyle = value
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_UI_STYLE, value).apply()
    }

    fun isVisuallyVerified(id: String?, username: String?): Boolean {
        val keys = listOfNotNull(id?.trim()?.lowercase()?.takeIf { it.isNotBlank() }, username?.trim()?.lowercase()?.takeIf { it.isNotBlank() })
        return keys.any { it in visualVerifiedUsers }
    }

    fun toggleVisualVerified(context: Context, id: String?, username: String?) {
        val key = username?.trim()?.lowercase()?.takeIf { it.isNotBlank() } ?: id?.trim()?.lowercase()?.takeIf { it.isNotBlank() } ?: return
        val next = visualVerifiedUsers.toMutableSet()
        if (key in next) next.remove(key) else next.add(key)
        visualVerifiedUsers = next
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putStringSet(KEY_VISUAL_VERIFIED, next).apply()
    }

    fun isFollowing(id: String?, username: String?): Boolean {
        val key = username?.trim()?.lowercase()?.takeIf { it.isNotBlank() } ?: id?.trim()?.lowercase()?.takeIf { it.isNotBlank() } ?: return false
        return key in followedUsers
    }

    fun toggleFollow(context: Context, id: String?, username: String?) {
        val key = username?.trim()?.lowercase()?.takeIf { it.isNotBlank() } ?: id?.trim()?.lowercase()?.takeIf { it.isNotBlank() } ?: return
        val next = followedUsers.toMutableSet()
        if (key in next) next.remove(key) else next.add(key)
        followedUsers = next
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putStringSet(KEY_FOLLOWED_USERS, next).apply()
    }
    var noAds by mutableStateOf(true)
    var hideWatermark by mutableStateOf(true)
    var autoPlay by mutableStateOf(true)
    var downloadVideos by mutableStateOf(true)
    var hideLive by mutableStateOf(false)
    var showRegion by mutableStateOf(true)
    var bypassGeoBlock by mutableStateOf(true)
    var useBackend by mutableStateOf(true)
    var usePocketBase by mutableStateOf(true)
    var developerMode by mutableStateOf(false)
    var showDeletedMessages by mutableStateOf(true)
    var region by mutableStateOf("US")
    var logoMode by mutableStateOf("default") // default, tiktok, custom
    var customLogoUrl by mutableStateOf("")
    var tiktokSessionId by mutableStateOf("")
    var useTikTokSession by mutableStateOf(false)
    var tiktokUsername by mutableStateOf("")
    var tiktokAvatarUrl by mutableStateOf("")
}
