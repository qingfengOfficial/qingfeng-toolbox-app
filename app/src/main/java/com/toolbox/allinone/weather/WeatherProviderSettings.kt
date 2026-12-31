package com.toolbox.allinone.weather

import android.content.Context
import com.toolbox.allinone.security.SecureVaultStore

/**
 * Single source of truth for weather provider selection and credentials.
 * API keys are stored in SecureVaultStore; SharedPreferences only keep non-secret settings.
 */
data class WeatherProviderSettings(
    val provider: String = "caiyun",
    val qweatherKey: String = "",
    val customKey: String = "",
    val customUrl: String = "",
    val customKeyParam: String = "key",
    val customKeyHeader: String = "",
    val qweatherHost: String = "",
    val weatherApiKey: String = "",
) {
    val activeKey: String
        get() = when (provider) {
            "custom" -> customKey
            "qweather", "auto" -> qweatherKey
            "weatherapi" -> weatherApiKey
            else -> ""
        }
}

object WeatherProviderSettingsStore {
    const val PREFS_NAME = "weather_preferences"
    const val KEY_QWEATHER = "weather_provider_qweather_key"
    const val KEY_CUSTOM = "weather_provider_custom_key"
    const val KEY_WEATHERAPI = "weather_provider_weatherapi_key"

    private fun weatherPrefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /** Move historical plaintext/shared credentials once, preserving their currently selected provider. */
    private fun migrateLegacyCredentials(context: Context) {
        val appPrefs = context.applicationContext.getSharedPreferences("toolbox_prefs", Context.MODE_PRIVATE)
        val prefs = weatherPrefs(context)
        val provider = prefs.getString("provider", "caiyun") ?: "caiyun"
        val destination = if (provider == "custom") KEY_CUSTOM else KEY_QWEATHER
        val existing = SecureVaultStore.get(context, destination)
        if (existing.isNullOrBlank()) {
            val oldSecure = SecureVaultStore.get(context, "weather_api_key")
            val oldWeatherPlain = prefs.getString("api_key", "").orEmpty().trim()
            val oldAppPlain = appPrefs.getString("weather_api_key", appPrefs.getString("api_key", "")).orEmpty().trim()
            val legacy = if (provider == "custom") {
                // The old weather-screen editor stored its currently selected provider key in these prefs.
                oldWeatherPlain.takeIf { it.isNotBlank() }
                    ?: oldAppPlain.takeIf { it.isNotBlank() }
                    ?: oldSecure?.takeIf { it.isNotBlank() }
            } else {
                oldSecure?.takeIf { it.isNotBlank() }
                    ?: oldWeatherPlain.takeIf { it.isNotBlank() }
                    ?: oldAppPlain.takeIf { it.isNotBlank() }
            }
            if (!legacy.isNullOrBlank()) SecureVaultStore.put(context, destination, legacy)
        }
        // Remove legacy plaintext copies only after the encrypted destination is available.
        if (!SecureVaultStore.get(context, destination).isNullOrBlank()) {
            prefs.edit().remove("api_key").apply()
            appPrefs.edit().remove("weather_api_key").remove("api_key").apply()
            if (!SecureVaultStore.get(context, "weather_api_key").isNullOrBlank()) {
                SecureVaultStore.remove(context, "weather_api_key")
            }
        }
    }

    fun load(context: Context): WeatherProviderSettings {
        migrateLegacyCredentials(context)
        val prefs = weatherPrefs(context)
        // 新安装默认走国内天气接口（免 Key）；旧版只迁移了和风 Key 的老用户继续保留和风源。
        val storedProvider = prefs.getString("provider", null)
        val defaultProvider = if (SecureVaultStore.get(context, KEY_QWEATHER).isNullOrBlank()) "caiyun" else "qweather"
        return WeatherProviderSettings(
            provider = (storedProvider ?: defaultProvider).lowercase().let {
                if (it in setOf("auto", "qweather", "openmeteo", "metno", "visualcrossing", "weatherapi", "caiyun", "custom")) it else defaultProvider
            },
            qweatherKey = SecureVaultStore.get(context, KEY_QWEATHER).orEmpty(),
            customKey = SecureVaultStore.get(context, KEY_CUSTOM).orEmpty(),
            customUrl = prefs.getString("custom_url", "").orEmpty(),
            customKeyParam = prefs.getString("custom_key_param", "key").orEmpty().ifBlank { "key" },
            customKeyHeader = prefs.getString("custom_key_header", "").orEmpty(),
            qweatherHost = prefs.getString("qweather_host", "").orEmpty(),
            weatherApiKey = SecureVaultStore.get(context, KEY_WEATHERAPI).orEmpty(),
        )
    }

    fun save(
        context: Context,
        provider: String,
        qweatherKey: String,
        customKey: String,
        customUrl: String,
        customKeyParam: String,
        customKeyHeader: String,
        qweatherHost: String,
        weatherApiKey: String = "",
    ): WeatherProviderSettings {
        val normalizedProvider = provider.lowercase().takeIf {
            it in setOf("auto", "qweather", "openmeteo", "metno", "visualcrossing", "weatherapi", "caiyun", "custom")
        } ?: "auto"
        val qKey = qweatherKey.trim()
        val cKey = customKey.trim()
        if (qKey.isBlank()) SecureVaultStore.remove(context, KEY_QWEATHER)
        else SecureVaultStore.put(context, KEY_QWEATHER, qKey)
        if (cKey.isBlank()) SecureVaultStore.remove(context, KEY_CUSTOM)
        else SecureVaultStore.put(context, KEY_CUSTOM, cKey)
        val weatherApiSecret = weatherApiKey.trim()
        if (weatherApiSecret.isBlank()) SecureVaultStore.remove(context, KEY_WEATHERAPI)
        else SecureVaultStore.put(context, KEY_WEATHERAPI, weatherApiSecret)

        weatherPrefs(context).edit()
            .putString("provider", normalizedProvider)
            .putString("custom_url", customUrl.trim())
            .putString("custom_key_param", customKeyParam.trim().ifBlank { "key" })
            .putString("custom_key_header", customKeyHeader.trim())
            .putString("qweather_host", qweatherHost.trim())
            .remove("api_key")
            .apply()
        return load(context)
    }

    fun displayName(provider: String): String = when (provider.lowercase()) {
        "openmeteo" -> "Open-Meteo"
        "metno" -> "MET Norway（免 Key · Open-Meteo 补足逐日与日出日落）"
        "visualcrossing" -> "Visual Crossing（免 Key · 公平使用限制）"
        "weatherapi" -> "WeatherAPI.com（免费层 · 需 Key）"
        "qweather" -> "和风天气"
        "caiyun" -> "国内天气接口（免 Key）"
        "custom" -> "自定义接口"
        else -> "自动（和风天气 / Open-Meteo）"
    }
}
