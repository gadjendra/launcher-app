package com.example.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.CropSquare
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Photo
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.model.InstalledApp
import java.util.concurrent.ConcurrentHashMap

object AppIconMapper {
    private class CachedIconEntry(val icon: ImageVector?)

    private val linearIconCache = ConcurrentHashMap<String, CachedIconEntry>(128)

    fun matchedLinearIconOrNull(app: InstalledApp): ImageVector? {
        val key = app.seedKey
        linearIconCache[key]?.let { return it.icon }
        val resolved = resolveLinearIconOrNull(app)
        linearIconCache.putIfAbsent(key, CachedIconEntry(resolved))
        return resolved
    }

    fun preload(apps: List<InstalledApp>) {
        for (app in apps) {
            val key = app.seedKey
            if (!linearIconCache.containsKey(key)) {
                linearIconCache.putIfAbsent(key, CachedIconEntry(resolveLinearIconOrNull(app)))
            }
        }
    }

    private fun resolveLinearIconOrNull(app: InstalledApp): ImageVector? {
        val hay = "${app.label.lowercase()} ${app.packageName.lowercase()}"
        return when {
            hay.containsAny("сообщ", "sms", "mms", "messag", "telegram", "whatsapp", "viber", "signal", "chat") ->
                Icons.Outlined.ChatBubbleOutline
            hay.containsAny("камер", "camera") ->
                Icons.Outlined.PhotoCamera
            hay.containsAny("браузер", "browser", "chrome", "firefox", "opera", "yandex.browser", "webview") ->
                Icons.Outlined.Language
            hay.containsAny("музык", "music", "audio", "spotify", "soundcloud", "radio", "радио", "плеер") ->
                Icons.Outlined.Headphones
            hay.containsAny("карт", "maps", "navigat", "2gis", "навигатор", "osmand") ->
                Icons.Outlined.LocationOn
            hay.containsAny("настройк", "settings") ->
                Icons.Outlined.Settings
            hay.containsAny("телефон", "звон", "dialer", "phone", "call") ->
                Icons.Outlined.Call
            hay.containsAny("контакт", "contact") ->
                Icons.Outlined.Person
            hay.containsAny("галере", "фото", "gallery", "photos") ->
                Icons.Outlined.Photo
            hay.containsAny("час", "будиль", "clock", "alarm", "deskclock") ->
                Icons.Outlined.Schedule
            hay.containsAny("календар", "calendar") ->
                Icons.Outlined.CalendarToday
            hay.containsAny("почт", "mail", "gmail") ->
                Icons.Outlined.MailOutline
            hay.containsAny("файл", "проводник", "files", "documentsui", "explorer") ->
                Icons.Outlined.Folder
            hay.containsAny("калькулятор", "calc") ->
                Icons.Outlined.Calculate
            hay.containsAny("замет", "notes", "keep") ->
                Icons.Outlined.EditNote
            hay.containsAny("магазин", "маркет", "store", "vending", "rustore", "f-droid") ->
                Icons.Outlined.ShoppingBag
            hay.containsAny("видео", "youtube", "video", "player", "vlc") ->
                Icons.Outlined.PlayCircle
            hay.containsAny("погод", "weather") ->
                Icons.Outlined.WbSunny
            hay.containsAny("терминал", "termux", "terminal") ->
                Icons.Outlined.Terminal
            else -> null
        }
    }

    fun iconFor(app: InstalledApp): ImageVector =
        matchedLinearIconOrNull(app) ?: Icons.Outlined.CropSquare

    private fun String.containsAny(vararg needles: String): Boolean {
        for (needle in needles) {
            if (contains(needle)) return true
        }
        return false
    }
}
