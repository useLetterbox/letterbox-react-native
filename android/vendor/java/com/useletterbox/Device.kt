package com.useletterbox

import android.content.Context
import android.os.Build
import androidx.core.content.pm.PackageInfoCompat
import org.json.JSONObject
import java.io.File
import java.util.Locale
import java.util.TimeZone

/** The SDK's version, sent with each session so support knows what's in the app. */
public const val LETTERBOX_SDK_VERSION: String = BuildConfig.SDK_VERSION

internal object Device {
    /** "android/1.0.0"; the React Native module says "expo/…". */
    @Volatile var sdkTag: String = "android/$LETTERBOX_SDK_VERSION"

    /** What app and phone this is, for the team. No identifiers: no advertising ID, no Android ID. */
    fun appInfo(context: Context): JSONObject {
        val info = JSONObject()
            .put("platform", "android")
            .put("osVersion", Build.VERSION.RELEASE ?: "")
            .put("device", model())
            .put("sdk", sdkTag)
            .put("appId", context.packageName)
        try {
            @Suppress("DEPRECATION")
            val pkg = context.packageManager.getPackageInfo(context.packageName, 0)
            pkg.versionName?.let { info.put("appVersion", it) }
            info.put("build", PackageInfoCompat.getLongVersionCode(pkg).toString())
        } catch (error: Exception) {
            // Left out if the system won't say.
        }
        return info
    }

    /** "Google Pixel 9", like support tools show it. */
    fun model(): String {
        val maker = Build.MANUFACTURER.orEmpty().replaceFirstChar { it.titlecase(Locale.ROOT) }
        val model = Build.MODEL.orEmpty()
        return if (model.startsWith(maker, ignoreCase = true)) model else "$maker $model".trim()
    }

    val language: String get() = Locale.getDefault().toLanguageTag()
    val timezone: String get() = TimeZone.getDefault().id
}

/** A few values kept on the phone (the session, what was registered for alerts). */
internal interface Prefs {
    operator fun get(key: String): String?
    operator fun set(key: String, value: String?)
}

/**
 * Kept in the app's no-backup folder, so a chat session never moves to another
 * phone through a backup.
 */
internal class FilePrefs(context: Context) : Prefs {
    private val file = File(context.noBackupFilesDir, "letterbox.json")
    private val lock = Any()
    private var values: JSONObject? = null

    private fun load(): JSONObject = values ?: try {
        JSONObject(file.readText())
    } catch (error: Exception) {
        JSONObject()
    }.also { values = it }

    override fun get(key: String): String? = synchronized(lock) { load().str(key) }

    override fun set(key: String, value: String?) {
        synchronized(lock) {
            val json = load()
            if (value == null) json.remove(key) else json.put(key, value)
            try {
                file.writeText(json.toString())
            } catch (error: Exception) {
                // Next launch opens a new session; nothing else is lost.
            }
        }
    }
}
