package com.example.pam

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Base64
import com.google.gson.Gson
import com.google.gson.JsonParser
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.UUID
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class Client(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val phone: String,
    val isDeleted: Boolean = false
)

data class ServiceItem(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val price: Int,
    val isDeleted: Boolean = false
)

data class ServiceSnapshot(
    val serviceId: String,
    val name: String,
    val price: Int
)

data class AppointmentRecord(
    val id: String = UUID.randomUUID().toString(),
    val date: String,
    val time: String,
    val clientId: String,
    val clientNameSnapshot: String,
    val clientPhoneSnapshot: String,
    val services: List<ServiceSnapshot>,
    val totalPrice: Int,
    val comment: String = ""
)

data class AppDatabaseState(
    val clients: List<Client> = emptyList(),
    val services: List<ServiceItem> = emptyList(),
    val records: List<AppointmentRecord> = emptyList()
)

enum class ThemeMode(val title: String) {
    LIGHT("Светлая"),
    DARK("Темная"),
    AUTO("Авто")
}

enum class Screen {
    CALENDAR, DAY_DETAILS, RECORD_FORM, CLIENTS, CLIENT_DETAILS, SERVICES, STATS, BACKUP
}
data class WallpaperSettings(
    val dim: Float = 0f,
    val blur: Float = 0f,
    val scale: Float = 1f,
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
    val rotation: Float = 0f,
    val flipX: Boolean = false
)

class StorageManager(private val context: Context) {
    private val gson = Gson()
    private val dbFile = File(context.filesDir, "pam_database.json")
    private val wallpaperFile = File(context.filesDir, "pam_wallpaper.jpg")
    private val prefs = context.getSharedPreferences("pam_prefs", Context.MODE_PRIVATE)

    fun loadDatabase(): AppDatabaseState {
        if (!dbFile.exists()) return AppDatabaseState()
        return try {
            val json = dbFile.readText()
            gson.fromJson(json, AppDatabaseState::class.java) ?: AppDatabaseState()
        } catch (_: Exception) {
            AppDatabaseState()
        }
    }

    fun saveDatabase(state: AppDatabaseState) {
        dbFile.writeText(gson.toJson(state))
    }

    fun getThemeMode(): ThemeMode {
        val saved = prefs.getString("theme_mode", ThemeMode.AUTO.name)
        return try {
            ThemeMode.valueOf(saved ?: ThemeMode.AUTO.name)
        } catch (_: Exception) {
            ThemeMode.AUTO
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        prefs.edit().putString("theme_mode", mode.name).apply()
    }

    fun getLastBackupDate(): String {
        return prefs.getString("last_backup", "Еще не создавался") ?: "Еще не создавался"
    }

    fun updateLastBackupDate() {
        val now = LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd.MM.yyyy в HH:mm"))
        prefs.edit().putString("last_backup", now).commit()
    }

    fun decodeCompressedBitmap(uri: Uri): Bitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            var sample = 1
            while (bounds.outWidth / sample > 1440 || bounds.outHeight / sample > 1440) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            val raw = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) } ?: return null
            val orientation = context.contentResolver.openInputStream(uri)?.use { input ->
                ExifInterface(input).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
            } ?: ExifInterface.ORIENTATION_NORMAL
            val degrees = when (orientation) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
            if (degrees == 0f) raw else {
                val matrix = Matrix().apply { postRotate(degrees) }
                Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
            }
        } catch (_: Exception) {
            null
        }
    }

    fun saveWallpaper(originalBitmap: Bitmap, settings: WallpaperSettings) {
        wallpaperFile.outputStream().use { out ->
            originalBitmap.compress(Bitmap.CompressFormat.JPEG, 88, out)
        }
        prefs.edit()
            .putFloat("wallpaper_dim", settings.dim)
            .putFloat("wallpaper_blur", settings.blur)
            .putFloat("wallpaper_scale", settings.scale)
            .putFloat("wallpaper_offset_x", settings.offsetX)
            .putFloat("wallpaper_offset_y", settings.offsetY)
            .putFloat("wallpaper_rotation", settings.rotation)
            .putBoolean("wallpaper_flip_x", settings.flipX)
            .commit()
    }

    fun loadWallpaperBitmap(): Bitmap? {
        if (!wallpaperFile.exists()) return null
        return try {
            BitmapFactory.decodeFile(wallpaperFile.absolutePath)
        } catch (_: Exception) {
            null
        }
    }

    fun getWallpaperSettings(): WallpaperSettings = WallpaperSettings(
        dim = prefs.getFloat("wallpaper_dim", 0f),
        blur = prefs.getFloat("wallpaper_blur", 0f),
        scale = prefs.getFloat("wallpaper_scale", 1f),
        offsetX = prefs.getFloat("wallpaper_offset_x", 0f),
        offsetY = prefs.getFloat("wallpaper_offset_y", 0f),
        rotation = prefs.getFloat("wallpaper_rotation", 0f),
        flipX = prefs.getBoolean("wallpaper_flip_x", false)
    )

    fun clearWallpaper() {
        if (wallpaperFile.exists()) wallpaperFile.delete()
        prefs.edit()
            .remove("wallpaper_dim").remove("wallpaper_blur")
            .remove("wallpaper_scale").remove("wallpaper_offset_x").remove("wallpaper_offset_y")
            .remove("wallpaper_rotation").remove("wallpaper_flip_x")
            .commit()
    }
    fun applyBlur(source: Bitmap, blurAmount: Float): Bitmap {
        if (blurAmount <= 0.02f) return source
        val radius = (blurAmount * 22f).roundToInt().coerceIn(1, 25)
        val maxSide = 360f
        val ratio = min(maxSide / source.width, maxSide / source.height).coerceAtMost(1f)
        val w = (source.width * ratio).roundToInt().coerceAtLeast(16)
        val h = (source.height * ratio).roundToInt().coerceAtLeast(16)
        val bmp = Bitmap.createScaledBitmap(source, w, h, true).copy(Bitmap.Config.ARGB_8888, true)

        val pix = IntArray(w * h)
        bmp.getPixels(pix, 0, w, 0, 0, w, h)
        val wm = w - 1
        val hm = h - 1
        val div = radius + radius + 1
        val r = IntArray(w * h)
        val g = IntArray(w * h)
        val b = IntArray(w * h)
        val vmin = IntArray(max(w, h))
        var divsum = (div + 1) shr 1
        divsum *= divsum
        val dv = IntArray(256 * divsum)
        for (i in dv.indices) dv[i] = i / divsum

        var yw = 0
        var yi = 0
        val stack = Array(div) { IntArray(3) }
        val r1 = radius + 1

        for (y in 0 until h) {
            var rinsum = 0; var ginsum = 0; var binsum = 0
            var routsum = 0; var goutsum = 0; var boutsum = 0
            var rsum = 0; var gsum = 0; var bsum = 0
            for (i in -radius..radius) {
                val p = pix[yi + min(wm, max(i, 0))]
                val sir = stack[i + radius]
                sir[0] = (p and 0xff0000) shr 16
                sir[1] = (p and 0x00ff00) shr 8
                sir[2] = p and 0x0000ff
                val rbs = r1 - kotlin.math.abs(i)
                rsum += sir[0] * rbs; gsum += sir[1] * rbs; bsum += sir[2] * rbs
                if (i > 0) { rinsum += sir[0]; ginsum += sir[1]; binsum += sir[2] }
                else { routsum += sir[0]; goutsum += sir[1]; boutsum += sir[2] }
            }
            var stackpointer = radius
            for (x in 0 until w) {
                r[yi] = dv[rsum]; g[yi] = dv[gsum]; b[yi] = dv[bsum]
                rsum -= routsum; gsum -= goutsum; bsum -= boutsum
                val stackstart = stackpointer - radius + div
                val sir = stack[stackstart % div]
                routsum -= sir[0]; goutsum -= sir[1]; boutsum -= sir[2]
                if (y == 0) vmin[x] = min(x + radius + 1, wm)
                val p = pix[yw + vmin[x]]
                sir[0] = (p and 0xff0000) shr 16; sir[1] = (p and 0x00ff00) shr 8; sir[2] = p and 0x0000ff
                rinsum += sir[0]; ginsum += sir[1]; binsum += sir[2]
                rsum += rinsum; gsum += ginsum; bsum += binsum
                stackpointer = (stackpointer + 1) % div
                val sirNext = stack[stackpointer % div]
                routsum += sirNext[0]; goutsum += sirNext[1]; boutsum += sirNext[2]
                rinsum -= sirNext[0]; ginsum -= sirNext[1]; binsum -= sirNext[2]
                yi++
            }
            yw += w
        }
        for (x in 0 until w) {
            var rinsum = 0; var ginsum = 0; var binsum = 0
            var routsum = 0; var goutsum = 0; var boutsum = 0
            var rsum = 0; var gsum = 0; var bsum = 0
            var yp = -radius * w
            for (i in -radius..radius) {
                yi = max(0, yp) + x
                val sir = stack[i + radius]
                sir[0] = r[yi]; sir[1] = g[yi]; sir[2] = b[yi]
                val rbs = r1 - kotlin.math.abs(i)
                rsum += r[yi] * rbs; gsum += g[yi] * rbs; bsum += b[yi] * rbs
                if (i > 0) { rinsum += sir[0]; ginsum += sir[1]; binsum += sir[2] }
                else { routsum += sir[0]; goutsum += sir[1]; boutsum += sir[2] }
                if (i < hm) yp += w
            }
            yi = x
            var stackpointer = radius
            for (y in 0 until h) {
                pix[yi] = (0xff000000.toInt() and pix[yi]) or (dv[rsum] shl 16) or (dv[gsum] shl 8) or dv[bsum]
                rsum -= routsum; gsum -= goutsum; bsum -= boutsum
                val stackstart = stackpointer - radius + div
                val sir = stack[stackstart % div]
                routsum -= sir[0]; goutsum -= sir[1]; boutsum -= sir[2]
                if (x == 0) vmin[y] = min(y + r1, hm) * w
                val p = x + vmin[y]
                sir[0] = r[p]; sir[1] = g[p]; sir[2] = b[p]
                rinsum += sir[0]; ginsum += sir[1]; binsum += sir[2]
                rsum += rinsum; gsum += ginsum; bsum += binsum
                stackpointer = (stackpointer + 1) % div
                val sirNext = stack[stackpointer]
                routsum += sirNext[0]; goutsum += sirNext[1]; boutsum += sirNext[2]
                rinsum -= sirNext[0]; ginsum -= sirNext[1]; binsum -= sirNext[2]
                yi += w
            }
        }
        bmp.setPixels(pix, 0, w, 0, 0, w, h)
        return bmp
    }
    fun parseBackupJson(rawJson: String): AppDatabaseState {
        val root = JsonParser.parseString(rawJson).asJsonObject
        if (root.has("isPamAndroidV1")) {
            if (root.has("wallpaperBase64")) {
                val b64 = root.get("wallpaperBase64")?.asString ?: ""
                if (b64.isNotBlank()) {
                    try {
                        wallpaperFile.writeBytes(Base64.decode(b64, Base64.DEFAULT))
                        prefs.edit()
                            .putFloat("wallpaper_dim", root.get("wallpaperDim")?.asFloat ?: 0f)
                            .putFloat("wallpaper_blur", root.get("wallpaperBlur")?.asFloat ?: 0f)
                            .putFloat("wallpaper_scale", root.get("wallpaperScale")?.asFloat ?: 1f)
                            .putFloat("wallpaper_offset_x", root.get("wallpaperOffsetX")?.asFloat ?: 0f)
                            .putFloat("wallpaper_offset_y", root.get("wallpaperOffsetY")?.asFloat ?: 0f)
                            .putFloat("wallpaper_rotation", root.get("wallpaperRotation")?.asFloat ?: 0f)
                            .putBoolean("wallpaper_flip_x", root.get("wallpaperFlipX")?.asBoolean ?: false)
                            .commit()
                    } catch (_: Exception) { }
                }
            }
            return gson.fromJson(rawJson, AppDatabaseState::class.java)
        }

        val parsedClients = mutableListOf<Client>()
        val clientsMap = mutableMapOf<String, Client>()
        if (root.has("clients") && root.get("clients").isJsonArray) {
            root.getAsJsonArray("clients").forEach { el ->
                val obj = el.asJsonObject
                val id = obj.get("id")?.asString ?: UUID.randomUUID().toString()
                val fullName = if (obj.has("name")) obj.get("name").asString else {
                    val f = obj.get("firstName")?.asString ?: ""
                    val l = obj.get("lastName")?.asString ?: ""
                    "$f $l".trim()
                }
                val phone = obj.get("phone")?.asString ?: ""
                val client = Client(id = id, name = fullName.ifEmpty { "Без имени" }, phone = phone)
                parsedClients.add(client)
                clientsMap[id] = client
            }
        }

        val parsedServices = mutableListOf<ServiceItem>()
        val servicesMap = mutableMapOf<String, ServiceItem>()
        if (root.has("services") && root.get("services").isJsonArray) {
            root.getAsJsonArray("services").forEach { el ->
                val obj = el.asJsonObject
                val id = obj.get("id")?.asString ?: UUID.randomUUID().toString()
                val name = obj.get("name")?.asString ?: "Услуга"
                val price = obj.get("price")?.asInt ?: 0
                val service = ServiceItem(id = id, name = name, price = price)
                parsedServices.add(service)
                servicesMap[id] = service
            }
        }

        val parsedRecords = mutableListOf<AppointmentRecord>()
        if (root.has("records") && root.get("records").isJsonArray) {
            root.getAsJsonArray("records").forEach { el ->
                val obj = el.asJsonObject
                val date = obj.get("date")?.asString ?: "2026-01-01"
                val time = obj.get("time")?.asString ?: "12:00"
                val clientId = obj.get("clientId")?.asString ?: ""
                val comment = obj.get("comment")?.asString ?: ""
                val client = clientsMap[clientId]
                val snapshots = mutableListOf<ServiceSnapshot>()
                if (obj.has("serviceIds") && obj.get("serviceIds").isJsonArray) {
                    obj.getAsJsonArray("serviceIds").forEach { sIdEl ->
                        val sId = sIdEl.asString
                        val srv = servicesMap[sId]
                        if (srv != null) snapshots.add(ServiceSnapshot(srv.id, srv.name, srv.price))
                        else snapshots.add(ServiceSnapshot(sId, "Услуга (архив)", 0))
                    }
                }
                parsedRecords.add(
                    AppointmentRecord(
                        date = date, time = time, clientId = clientId,
                        clientNameSnapshot = client?.name ?: "Неизвестный клиент",
                        clientPhoneSnapshot = client?.phone ?: "",
                        services = snapshots, totalPrice = snapshots.sumOf { it.price }, comment = comment
                    )
                )
            }
        }
        return AppDatabaseState(clients = parsedClients, services = parsedServices, records = parsedRecords)
    }

    fun exportBackupJson(state: AppDatabaseState): String {
        val s = getWallpaperSettings()
        val map = mutableMapOf<String, Any>(
            "isPamAndroidV1" to true, "exportedAt" to LocalDateTime.now().toString(),
            "clients" to state.clients, "services" to state.services, "records" to state.records
        )
        if (wallpaperFile.exists()) {
            try {
                map["wallpaperBase64"] = Base64.encodeToString(wallpaperFile.readBytes(), Base64.NO_WRAP)
                map["wallpaperDim"] = s.dim
                map["wallpaperBlur"] = s.blur
                map["wallpaperScale"] = s.scale
                map["wallpaperOffsetX"] = s.offsetX
                map["wallpaperOffsetY"] = s.offsetY
                map["wallpaperRotation"] = s.rotation
                map["wallpaperFlipX"] = s.flipX
            } catch (_: Exception) { }
        }
        return gson.toJson(map)
    }
}
