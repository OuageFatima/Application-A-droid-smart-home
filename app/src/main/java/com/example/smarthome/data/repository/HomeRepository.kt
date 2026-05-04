package com.example.smarthome.data.repository
import android.content.Context
import android.util.Log
import com.example.smarthome.data.model.*
import com.example.smarthome.data.mqtt.MqttConfig
import com.example.smarthome.data.mqtt.MqttManager
import com.example.smarthome.data.mqtt.MqttTopics
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class HomeRepository(private val context: Context) {
    private val TAG = "HomeRepository"
    val mqttManager = MqttManager(context)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    // ── État global observable ──────────────────────────────────────────────
    private val _homeState = MutableStateFlow(HomeState())
    val homeState: StateFlow<HomeState> = _homeState

    // ── Flux d'alertes ──────────────────────────────────────────────────────
    private val _alerts = MutableSharedFlow<String>(extraBufferCapacity = 10)
    val alerts: SharedFlow<String> = _alerts

    // ── Gestion anti-brute force garage ────────────────────────────────────
    private var garageFailedAttempts = 0
    private var garageLockoutUntil  = 0L
    private var configuredGaragePassword = "1234" // modifiable depuis Settings

    init {
        observeMqttMessages()
    }

    // ── Connexion MQTT ──────────────────────────────────────────────────────

    fun connect(config: MqttConfig) = mqttManager.connect(config)
    fun disconnect() = mqttManager.disconnect()
    val connectionState = mqttManager.connectionState

    // ── Observation des messages MQTT entrants ──────────────────────────────

    private fun observeMqttMessages() {
        scope.launch {
            mqttManager.incomingMessages.collect { msg ->
                handleIncomingMessage(msg.topic, msg.payload)
            }
        }
    }

    private suspend fun handleIncomingMessage(topic: String, payload: String) {
        val state = _homeState.value
        when {

            // Lumières
            topic.matches(Regex("home/lights/([^/]+)/([^/]+)/status")) -> {
                val parts = topic.split("/")
                val room = parts[2]; val lightId = parts[3]
                val isOn = payload == "ON"
                val updatedRooms = state.rooms.map { r ->
                    if (r.id == room) r.copy(lights = r.lights.map { l ->
                        if (l.id == lightId) l.copy(isOn = isOn) else l
                    }) else r
                }
                _homeState.value = state.copy(rooms = updatedRooms)
            }

            // Garage status
            topic == MqttTopics.GARAGE_STATUS -> {
                val garageState = when (payload) {
                    "OPEN"   -> GarageState.OPEN
                    "CLOSED" -> GarageState.CLOSED
                    "MOVING" -> GarageState.MOVING
                    else     -> GarageState.UNKNOWN
                }
                _homeState.value = state.copy(garage = state.garage.copy(state = garageState))
            }

            // Gaz
            topic == MqttTopics.GAS_LEVEL -> {
                val ppm = payload.toFloatOrNull() ?: 0f
                _homeState.value = state.copy(gas = state.gas.copy(levelPpm = ppm))
            }
            topic == MqttTopics.GAS_ALERT -> {
                val alert = when (payload) {
                    "LOW"      -> GasAlertLevel.LOW
                    "CRITICAL" -> GasAlertLevel.CRITICAL
                    else       -> GasAlertLevel.NORMAL
                }
                _homeState.value = state.copy(gas = state.gas.copy(alertLevel = alert))
                if (alert == GasAlertLevel.LOW) {
                    _alerts.emit("⚠️ Alerte gaz faible détectée !")
                } else if (alert == GasAlertLevel.CRITICAL) {
                    _alerts.emit("🚨 Fuite de gaz critique ! Fenêtres ouvertes automatiquement.")
                    // ESP32 ouvre les fenêtres automatiquement via son firmware
                }
            }

            // Climatique
            topic == MqttTopics.CLIMATE_TEMPERATURE -> {
                val temp = payload.toFloatOrNull() ?: 0f
                val alert = when {
                    temp > 35f -> ClimateAlert.HIGH_TEMP
                    temp < 10f -> ClimateAlert.LOW_TEMP
                    else       -> ClimateAlert.NORMAL
                }
                _homeState.value = state.copy(climate = state.climate.copy(temperature = temp, alertType = alert))
                if (alert != ClimateAlert.NORMAL)
                    _alerts.emit("🌡️ Température anormale: ${temp}°C")
            }
            topic == MqttTopics.CLIMATE_HUMIDITY -> {
                val hum = payload.toFloatOrNull() ?: 0f
                _homeState.value = state.copy(climate = state.climate.copy(humidity = hum))
            }
            topic == MqttTopics.CLIMATE_FAN_STATUS -> {
                _homeState.value = state.copy(climate = state.climate.copy(isFanOn = payload == "ON"))
            }

            // Mouvement
            topic.matches(Regex("home/motion/([^/]+)")) -> {
                val zone = topic.split("/")[2]
                val detected = payload == "DETECTED"
                val updatedZones = state.motionZones.map { z ->
                    if (z.id == zone) z.copy(isDetected = detected) else z
                }
                _homeState.value = state.copy(motionZones = updatedZones)
                if (detected && state.absence.isActive) {
                    _alerts.emit("🚨 Intrusion détectée dans : $zone !")
                }
            }

            // Absence
            topic == MqttTopics.ABSENCE_STATUS -> {
                _homeState.value = state.copy(absence = AbsenceState(payload == "ON"))
            }

            // Arrosage
            topic == MqttTopics.IRRIGATION_STATUS -> {
                _homeState.value = state.copy(irrigation = IrrigationState(payload == "ON"))
            }

            // Porte
            topic == MqttTopics.DOOR_STATUS -> {
                _homeState.value = state.copy(door = DoorState(payload == "OPEN"))
            }
        }
    }

    // ═══════════════════════════════════════════════════════════════════════
    // COMMANDES VERS ESP32
    // ═══════════════════════════════════════════════════════════════════════

    // ── M1 : Éclairage ─────────────────────────────────────────────────────

    fun toggleLight(room: String, lightId: String, on: Boolean) {
        mqttManager.publish(MqttTopics.lightSet(room, lightId), if (on) "ON" else "OFF")
    }

    fun toggleRoomLights(room: String, on: Boolean) {
        mqttManager.publish(MqttTopics.roomLightsSet(room), if (on) "ON" else "OFF")
    }

    fun toggleAllLights(on: Boolean) {
        _homeState.value.rooms.forEach { room ->
            toggleRoomLights(room.id, on)
        }
    }

    // ── M2 : Garage ────────────────────────────────────────────────────────

    fun openGarageWithPassword(attemptedPassword: String): GaragePasswordResult {
        // Vérification du lockout
        val now = System.currentTimeMillis()
        if (now < garageLockoutUntil) {
            val remaining = ((garageLockoutUntil - now) / 1000).toInt()
            return GaragePasswordResult.LOCKED_OUT(remaining)
        }

        return if (attemptedPassword == configuredGaragePassword) {
            garageFailedAttempts = 0
            mqttManager.publish(MqttTopics.GARAGE_COMMAND_SET, "OPEN")
            GaragePasswordResult.SUCCESS
        } else {
            garageFailedAttempts++
            if (garageFailedAttempts >= 3) {
                garageLockoutUntil = now + 5 * 60 * 1000L // 5 minutes
                garageFailedAttempts = 0
                scope.launch {
                    _alerts.emit("🔒 Garage verrouillé pour 5 minutes (3 tentatives échouées)")
                }
                GaragePasswordResult.LOCKED_OUT(300)
            } else {
                GaragePasswordResult.WRONG_PASSWORD(3 - garageFailedAttempts)
            }
        }
    }

    fun closeGarage() = mqttManager.publish(MqttTopics.GARAGE_COMMAND_SET, "CLOSE")

    fun updateGaragePassword(newPassword: String) {
        configuredGaragePassword = newPassword
        mqttManager.publish(MqttTopics.GARAGE_PASSWORD_SET, newPassword, retained = true)
    }

    // ── M3 : Climatique ────────────────────────────────────────────────────

    fun setFan(on: Boolean)              = mqttManager.publish(MqttTopics.CLIMATE_FAN_SET, if (on) "ON" else "OFF")
    fun setFanSpeed(speed: FanSpeed)     = mqttManager.publish(MqttTopics.CLIMATE_FAN_SPEED, speed.name)
    fun setFanAutoMode(on: Boolean)      = mqttManager.publish(MqttTopics.CLIMATE_FAN_AUTO, if (on) "ON" else "OFF")

    // ── M4 : Mouvement ─────────────────────────────────────────────────────

    fun setMotionSensitivity(zoneId: String, level: Int) {
        require(level in 1..3)
        mqttManager.publish(MqttTopics.motionSensitivity(zoneId), level.toString())
    }

    fun setMotionTimeout(zoneId: String, minutes: Int) {
        mqttManager.publish(MqttTopics.motionTimeout(zoneId), minutes.toString())
    }

    // ── M5 : Mode Absence ──────────────────────────────────────────────────

    fun setAbsenceMode(active: Boolean) {
        mqttManager.publish(MqttTopics.ABSENCE_SET, if (active) "ON" else "OFF")
        if (active) {
            // L'ESP32 gère les actions automatiques,
            // mais on envoie aussi les commandes depuis l'app comme fallback
            scope.launch {
                delay(500)
                toggleAllLights(false)
                closeGarage()
                _alerts.emit("🏠 Mode absence activé")
            }
        }
    }

    // ── M6 : Arrosage ──────────────────────────────────────────────────────

    fun setIrrigation(on: Boolean) = mqttManager.publish(MqttTopics.IRRIGATION_SET, if (on) "ON" else "OFF")

    // ── M7 : Porte d'accès ─────────────────────────────────────────────────

    fun setDoor(open: Boolean) = mqttManager.publish(MqttTopics.DOOR_SET, if (open) "OPEN" else "CLOSE")
}

// ── Résultat authentification garage ───────────────────────────────────────
sealed class GaragePasswordResult {
    object SUCCESS : GaragePasswordResult()
    data class WRONG_PASSWORD(val remainingAttempts: Int) : GaragePasswordResult()
    data class LOCKED_OUT(val remainingSeconds: Int) : GaragePasswordResult()
}

