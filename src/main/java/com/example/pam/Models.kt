package com.example.pam

import android.content.Context
import com.google.gson.Gson
import com.google.gson.JsonParser
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.UUID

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
    CALENDAR, DAY_DETAILS, RECORD_FORM, CLIENTS, SERVICES, STATS, BACKUP
}

class StorageManager(context: Context) {
    private val gson = Gson()
    private val dbFile = File(context.filesDir, "pam_database.json")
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

    fun parseBackupJson(rawJson: String): AppDatabaseState {
        val root = JsonParser.parseString(rawJson).asJsonObject
        if (root.has("isPamAndroidV1")) {
            return gson.fromJson(rawJson, AppDatabaseState::class.java)
        }

        val parsedClients = mutableListOf<Client>()
        val clientsMap = mutableMapOf<String, Client>()
        if (root.has("clients") && root.get("clients").isJsonArray) {
            root.getAsJsonArray("clients").forEach { el ->
                val obj = el.asJsonObject
                val id = obj.get("id")?.asString ?: UUID.randomUUID().toString()
                val fullName = if (obj.has("name")) {
                    obj.get("name").asString
                } else {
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
                        if (srv != null) {
                            snapshots.add(ServiceSnapshot(srv.id, srv.name, srv.price))
                        } else {
                            snapshots.add(ServiceSnapshot(sId, "Услуга (архив)", 0))
                        }
                    }
                }
                val total = snapshots.sumOf { it.price }
                parsedRecords.add(
                    AppointmentRecord(
                        date = date,
                        time = time,
                        clientId = clientId,
                        clientNameSnapshot = client?.name ?: "Неизвестный клиент",
                        clientPhoneSnapshot = client?.phone ?: "",
                        services = snapshots,
                        totalPrice = total,
                        comment = comment
                    )
                )
            }
        }

        return AppDatabaseState(
            clients = parsedClients,
            services = parsedServices,
            records = parsedRecords
        )
    }

    fun exportBackupJson(state: AppDatabaseState): String {
        val map = mapOf(
            "isPamAndroidV1" to true,
            "exportedAt" to LocalDateTime.now().toString(),
            "clients" to state.clients,
            "services" to state.services,
            "records" to state.records
        )
        return gson.toJson(map)
    }
}
