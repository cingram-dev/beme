package com.ingram.beme.data

import android.content.Context
import android.content.SharedPreferences
import java.util.UUID

/**
 * Local persistent session manager for BeMe.
 * 
 * Securely persists authentication state, user handle, profile role,
 * and onboarding status across app restarts and process recreation.
 */
class UserSessionManager(context: Context) {

    private val prefs: SharedPreferences = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    init {
        // Sanitize legacy sessions from early prototype builds
        val handle = prefs.getString(KEY_USER_HANDLE, "") ?: ""
        val name = prefs.getString(KEY_USER_NAME, "") ?: ""
        val email = prefs.getString(KEY_USER_EMAIL, "") ?: ""
        if (handle.contains("camill", ignoreCase = true) ||
            name.contains("camill", ignoreCase = true) ||
            email.contains("camill", ignoreCase = true) ||
            handle.contains("camille", ignoreCase = true) ||
            name.contains("camille", ignoreCase = true) ||
            email.contains("camille", ignoreCase = true)
        ) {
            clearSession()
        }
    }

    companion object {
        private const val PREF_NAME = "beme_user_session_prefs"
        private const val KEY_IS_LOGGED_IN = "key_is_logged_in"
        private const val KEY_USER_ID = "key_user_id"
        private const val KEY_USER_HANDLE = "key_user_handle"
        private const val KEY_IS_MUA = "key_is_mua"
        private const val KEY_USER_NAME = "key_user_name"
        private const val KEY_USER_EMAIL = "key_user_email"
        private const val KEY_USER_BIO = "key_user_bio"
        private const val KEY_USER_AVATAR_URL = "key_user_avatar_url"
        private const val KEY_TUTORIAL_COMPLETED = "key_tutorial_completed"
    }

    var userId: String
        get() {
            val existing = prefs.getString(KEY_USER_ID, null)
            if (!existing.isNullOrBlank()) return existing
            val generated = "usr_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            prefs.edit().putString(KEY_USER_ID, generated).apply()
            return generated
        }
        set(value) {
            if (value.isNotBlank()) {
                prefs.edit().putString(KEY_USER_ID, value).apply()
            }
        }

    var userBio: String
        get() = prefs.getString(KEY_USER_BIO, "") ?: ""
        set(value) = prefs.edit().putString(KEY_USER_BIO, value).apply()

    var userAvatarUrl: String
        get() = prefs.getString(KEY_USER_AVATAR_URL, "") ?: ""
        set(value) = prefs.edit().putString(KEY_USER_AVATAR_URL, value).apply()

    var isLoggedIn: Boolean
        get() = prefs.getBoolean(KEY_IS_LOGGED_IN, false)
        set(value) = prefs.edit().putBoolean(KEY_IS_LOGGED_IN, value).apply()

    var userHandle: String
        get() = prefs.getString(KEY_USER_HANDLE, "") ?: ""
        set(value) = prefs.edit().putString(KEY_USER_HANDLE, value).apply()

    var isMUA: Boolean
        get() = prefs.getBoolean(KEY_IS_MUA, false)
        set(value) = prefs.edit().putBoolean(KEY_IS_MUA, value).apply()

    var userName: String
        get() = prefs.getString(KEY_USER_NAME, "") ?: ""
        set(value) = prefs.edit().putString(KEY_USER_NAME, value).apply()

    var userEmail: String
        get() = prefs.getString(KEY_USER_EMAIL, "") ?: ""
        set(value) = prefs.edit().putString(KEY_USER_EMAIL, value).apply()

    var hasCompletedTutorial: Boolean
        get() = prefs.getBoolean(KEY_TUTORIAL_COMPLETED, false)
        set(value) = prefs.edit().putBoolean(KEY_TUTORIAL_COMPLETED, value).apply()

    fun saveSession(
        name: String,
        handle: String,
        email: String,
        isMUA: Boolean
    ) {
        prefs.edit()
            .putBoolean(KEY_IS_LOGGED_IN, true)
            .putString(KEY_USER_NAME, name)
            .putString(KEY_USER_HANDLE, handle)
            .putString(KEY_USER_EMAIL, email)
            .putBoolean(KEY_IS_MUA, isMUA)
            .apply()
    }

    fun saveSession(
        handle: String,
        isMUA: Boolean
    ) {
        saveSession(
            name = handle.removePrefix("@"),
            handle = handle,
            email = "",
            isMUA = isMUA
        )
    }

    fun completeTutorial() {
        prefs.edit()
            .putBoolean(KEY_TUTORIAL_COMPLETED, true)
            .apply()
    }

    fun clearSession() {
        prefs.edit()
            .putBoolean(KEY_IS_LOGGED_IN, false)
            .putString(KEY_USER_HANDLE, "")
            .putBoolean(KEY_IS_MUA, false)
            .putString(KEY_USER_NAME, "")
            .putString(KEY_USER_EMAIL, "")
            .putString(KEY_USER_BIO, "")
            .putString(KEY_USER_AVATAR_URL, "")
            .apply()
    }
}
