package com.example.irrigation_system

import android.content.Context
import android.content.SharedPreferences
import android.util.Base64
import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Locale
import java.util.UUID
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

const val CONTROLLER_SLOTS = 3
const val MAX_WATERING_SECONDS = 600
private const val DEMO_EMAIL = "demo@example.com"
private const val HOUR = 3_600_000L

enum class WateringMode(@get:StringRes val label: Int) {
    MANUAL(R.string.mode_manual),
    SCHEDULE(R.string.mode_schedule),
    MOISTURE(R.string.mode_moisture),
    COMBINED(R.string.mode_combined);

    val usesSchedule get() = this == SCHEDULE || this == COMBINED
    val usesMoisture get() = this == MOISTURE || this == COMBINED
}

data class Schedule(val hour: Int, val minute: Int, val days: Set<Int>) {
    val time get() = "%02d:%02d".format(Locale.ROOT, hour, minute)
}

data class Plant(
    val slot: Int,
    val name: String,
    val species: String,
    val mode: WateringMode = WateringMode.MANUAL,
    val threshold: Int = 35,
    val maxSeconds: Int = 30,
    val schedules: List<Schedule> = emptyList(),
    val readings: List<Reading> = emptyList(),
    val id: String = UUID.randomUUID().toString(),
)

data class Reading(val time: Long, val moisture: Int)
data class Environment(val time: Long, val temperature: Double, val humidity: Int)
data class Account(val name: String, val email: String) {
    val isGuest get() = email == DEMO_EMAIL
}

data class Watering(
    val slot: Int,
    val plantId: String,
    val plantName: String,
    val startedAt: Long,
    val plannedEnd: Long,
    val stoppedAt: Long? = null,
    val reason: WateringMode = WateringMode.MANUAL,
) {
    fun isRunning(now: Long) = stoppedAt == null && now < plannedEnd

    @StringRes
    fun status(now: Long) = when {
        stoppedAt != null -> R.string.watering_stopped
        isRunning(now) -> R.string.watering_running
        else -> R.string.watering_completed
    }

    fun elapsed(now: Long) = ((minOf(stoppedAt ?: now, plannedEnd) - startedAt)
        .coerceAtLeast(0) / 1000).toInt()
}

data class Garden(
    val plants: List<Plant> = emptyList(),
    val events: List<Watering> = emptyList(),
    val environment: Environment? = null,
) {
    fun activeWatering(now: Long) = events.firstOrNull { it.isRunning(now) }
}

interface IrrigationRepository {
    val account: Account?
    val garden: Garden
    @StringRes
    suspend fun signIn(email: String, password: String): Int?
    @StringRes
    suspend fun register(name: String, email: String, password: String): Int?
    fun openDemo()
    fun signOut()
    fun addPlant(slot: Int, name: String, species: String): Boolean
    fun savePlant(plant: Plant)
    fun removePlant(plantId: String): Boolean
    fun startWatering(slot: Int, seconds: Int): Boolean
    fun stopWatering()
    fun clearWateringHistory()
}

/** Local implementation for the demo. A server-backed implementation can use the same domain models. */
class LocalIrrigationRepository(context: Context) : IrrigationRepository {
    private val store: SharedPreferences =
        context.getSharedPreferences("irrigation_demo", Context.MODE_PRIVATE)

    override var account by mutableStateOf(
        store.getString("session", null)?.let(::readAccount)
    )
        private set

    override var garden by mutableStateOf(account?.let { readGarden(it.email) } ?: Garden())
        private set

    override suspend fun signIn(email: String, password: String): Int? {
        val key = email.trim().lowercase(Locale.ROOT)
        val saved = getJson("account/$key") ?: return R.string.invalid_credentials
        val expected = Base64.decode(saved.getString("hash"), Base64.NO_WRAP)
        val salt = Base64.decode(saved.getString("salt"), Base64.NO_WRAP)
        val matches = withContext(Dispatchers.Default) {
            MessageDigest.isEqual(expected, passwordHash(password, salt))
        }
        if (!matches) return R.string.invalid_credentials
        signInAs(Account(saved.getString("name"), key))
        return null
    }

    override suspend fun register(name: String, email: String, password: String): Int? {
        val key = email.trim().lowercase(Locale.ROOT)
        if (key == DEMO_EMAIL || store.contains("account/$key")) {
            return R.string.email_in_use
        }
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val hash = withContext(Dispatchers.Default) { passwordHash(password, salt) }
        store.edit().putString("account/$key", JSONObject()
            .put("name", name.trim())
            .put("salt", Base64.encodeToString(salt, Base64.NO_WRAP))
            .put("hash", Base64.encodeToString(hash, Base64.NO_WRAP))
            .toString()).apply()
        signInAs(Account(name.trim(), key))
        return null
    }

    override fun openDemo() {
        signInAs(Account("", DEMO_EMAIL))
        if (!store.contains("garden/$DEMO_EMAIL")) saveGarden(garden)
    }

    override fun signOut() {
        store.edit().remove("session").apply()
        account = null
        garden = Garden()
    }

    override fun addPlant(slot: Int, name: String, species: String): Boolean {
        if (slot !in 1..CONTROLLER_SLOTS || name.isBlank() || garden.plants.any { it.slot == slot }) {
            return false
        }
        val plant = Plant(slot, name.trim(), species.trim())
        saveGarden(garden.copy(plants = (garden.plants + plant).sortedBy { it.slot }))
        return true
    }

    override fun savePlant(plant: Plant) {
        val plants = garden.plants.map { if (it.id == plant.id) plant else it }
        saveGarden(garden.copy(plants = plants))
    }

    override fun removePlant(plantId: String): Boolean {
        if (garden.activeWatering(System.currentTimeMillis())?.plantId == plantId) return false
        saveGarden(garden.copy(plants = garden.plants.filterNot { it.id == plantId }))
        return true
    }

    override fun startWatering(slot: Int, seconds: Int): Boolean {
        val plant = garden.plants.firstOrNull { it.slot == slot } ?: return false
        val now = System.currentTimeMillis()
        if (seconds !in 1..plant.maxSeconds || garden.activeWatering(now) != null) return false
        val event = Watering(slot, plant.id, plant.name, now, now + seconds * 1000L)
        saveGarden(garden.copy(events = listOf(event) + garden.events))
        return true
    }

    override fun stopWatering() {
        val now = System.currentTimeMillis()
        val events = garden.events.map { if (it.isRunning(now)) it.copy(stoppedAt = now) else it }
        saveGarden(garden.copy(events = events))
    }

    override fun clearWateringHistory() {
        val now = System.currentTimeMillis()
        saveGarden(garden.copy(events = garden.events.filter { it.isRunning(now) }))
    }

    private fun readAccount(email: String): Account? {
        if (email == DEMO_EMAIL) return Account("", DEMO_EMAIL)
        return getJson("account/$email")?.let { Account(it.getString("name"), email) }
    }

    private fun signInAs(user: Account) {
        garden = readGarden(user.email)
        store.edit().putString("session", user.email).apply()
        account = user
    }

    private fun getJson(key: String) = store.getString(key, null)?.let(::JSONObject)

    private fun readGarden(email: String): Garden {
        val data = getJson("garden/$email") ?: return if (email == DEMO_EMAIL) demoGarden() else Garden()
        val plants = data.getJSONArray("plants").items { plant ->
            val slot = plant.getInt("slot")
            Plant(
                slot = slot,
                name = plant.getString("name"),
                species = plant.getString("species"),
                mode = WateringMode.valueOf(plant.getString("mode")),
                threshold = plant.getInt("threshold"),
                maxSeconds = plant.getInt("maxSeconds"),
                schedules = plant.getJSONArray("schedules").items { schedule ->
                    val days = schedule.getJSONArray("days")
                    Schedule(schedule.getInt("hour"), schedule.getInt("minute"),
                        (0 until days.length()).map(days::getInt).toSet())
                },
                readings = plant.getJSONArray("readings").items {
                    Reading(it.getLong("time"), it.getInt("moisture"))
                },
                id = plant.optString("id", "legacy-$slot"),
            )
        }
        val events = data.getJSONArray("events").items { event ->
            val slot = event.getInt("slot")
            val plant = plants.find { it.slot == slot }
            Watering(
                slot = slot,
                plantId = event.optString("plantId", plant?.id ?: "legacy-$slot"),
                plantName = event.optString("plantName", plant?.name.orEmpty()),
                startedAt = event.getLong("start"),
                plannedEnd = event.getLong("end"),
                stoppedAt = if (event.isNull("stop")) null else event.getLong("stop"),
                reason = when (val reason = event.getString("reason")) {
                    "Вручную" -> WateringMode.MANUAL
                    "По расписанию" -> WateringMode.SCHEDULE
                    "По влажности" -> WateringMode.MOISTURE
                    else -> WateringMode.entries.firstOrNull { it.name == reason } ?: WateringMode.MANUAL
                },
            )
        }
        val environment = data.optJSONObject("environment")?.let {
            Environment(it.getLong("time"), it.getDouble("temperature"), it.getInt("humidity"))
        }
        return Garden(plants, events, environment)
    }

    private fun saveGarden(value: Garden) {
        val email = account?.email ?: return
        val plants = value.plants.toJson { plant ->
            JSONObject().put("slot", plant.slot).put("id", plant.id)
                .put("name", plant.name).put("species", plant.species)
                .put("mode", plant.mode.name).put("threshold", plant.threshold)
                .put("maxSeconds", plant.maxSeconds)
                .put("schedules", plant.schedules.toJson {
                    JSONObject().put("hour", it.hour).put("minute", it.minute)
                        .put("days", JSONArray(it.days.sorted()))
                })
                .put("readings", plant.readings.toJson {
                    JSONObject().put("time", it.time).put("moisture", it.moisture)
                })
        }
        val events = value.events.toJson {
            JSONObject().put("slot", it.slot).put("start", it.startedAt).put("end", it.plannedEnd)
                .put("plantId", it.plantId).put("plantName", it.plantName)
                .put("stop", it.stoppedAt ?: JSONObject.NULL).put("reason", it.reason.name)
        }
        val environment = value.environment?.let {
            JSONObject().put("time", it.time).put("temperature", it.temperature)
                .put("humidity", it.humidity)
        }
        val data = JSONObject().put("plants", plants).put("events", events)
            .put("environment", environment ?: JSONObject.NULL)
        store.edit().putString("garden/$email", data.toString()).apply()
        garden = value
    }
}

private fun passwordHash(password: String, salt: ByteArray): ByteArray {
    val spec = PBEKeySpec(password.toCharArray(), salt, 300_000, 256)
    return try {
        SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1").generateSecret(spec).encoded
    } finally {
        spec.clearPassword()
    }
}

private fun <T> JSONArray.items(transform: (JSONObject) -> T): List<T> =
    (0 until length()).map { transform(getJSONObject(it)) }

private fun <T> Iterable<T>.toJson(transform: (T) -> JSONObject) =
    JSONArray().also { array -> forEach { array.put(transform(it)) } }

private fun demoGarden(): Garden {
    val now = System.currentTimeMillis()
    fun readings(vararg values: Int) = values.mapIndexed { index, value ->
        Reading(now - (values.lastIndex - index) * 24 * HOUR, value)
    }
    val plants = listOf(
        Plant(1, "Монстера", "Monstera deliciosa", WateringMode.COMBINED,
            schedules = listOf(Schedule(9, 0, setOf(0, 3))),
            readings = readings(52, 48, 44, 38, 57, 51, 46)),
        Plant(2, "Фикус", "Ficus elastica", WateringMode.MANUAL,
            readings = readings(62, 57, 51, 45, 42, 38, 34)),
    )
    fun pastWatering(plant: Plant, hoursAgo: Int, seconds: Int, mode: WateringMode): Watering {
        val start = now - hoursAgo * HOUR
        return Watering(plant.slot, plant.id, plant.name, start, start + seconds * 1000L, reason = mode)
    }
    val events = listOf(
        pastWatering(plants[0], 20, 30, WateringMode.SCHEDULE),
        pastWatering(plants[1], 69, 20, WateringMode.MANUAL),
        pastWatering(plants[0], 116, 25, WateringMode.MOISTURE),
    )
    return Garden(plants, events, Environment(now, 23.4, 58))
}
