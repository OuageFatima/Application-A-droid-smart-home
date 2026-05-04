package com.example.smarthome.viewmodel
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.smarthome.data.model.*
import com.example.smarthome.data.mqtt.MqttConfig
import com.example.smarthome.data.repository.GaragePasswordResult
import com.example.smarthome.data.repository.HomeRepository
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
class HomeViewModel(application: Application) : AndroidViewModel(application) {
    val repository = HomeRepository(application)

    // ── Observables exposés à l'UI ─────────────────────────────────────────
    val homeState        = repository.homeState
    val connectionState  = repository.connectionState
    val alerts           = repository.alerts

    // ── Confirmation vocale TTS ─────────────────────────────────────────────
    private val _ttsMessage = MutableSharedFlow<String>(extraBufferCapacity = 5)
    val ttsMessage: SharedFlow<String> = _ttsMessage

    // ── Résultat garage ────────────────────────────────────────────────────
    private val _garageResult = MutableSharedFlow<GaragePasswordResult>(extraBufferCapacity = 1)
    val garageResult: SharedFlow<GaragePasswordResult> = _garageResult

    // ── Connexion MQTT ──────────────────────────────────────────────────────

    fun connect(brokerUrl: String, username: String = "", password: String = "") {
        repository.connect(MqttConfig(brokerUrl = brokerUrl, username = username, password = password))
    }

    override fun onCleared() {
        super.onCleared()
        repository.disconnect()
    }

    // ═══════════════════════════════════════════════════════════════════════
    // MODULE 1 — ÉCLAIRAGE
    // ═══════════════════════════════════════════════════════════════════════

    fun toggleLight(room: String, lightId: String, on: Boolean) {
        repository.toggleLight(room, lightId, on)
        val action = if (on) "allumée" else "éteinte"
        speak("Lumière $lightId $action")
    }

    fun toggleRoomLights(room: String, on: Boolean) {
        repository.toggleRoomLights(room, on)
        val action = if (on) "allumées" else "éteintes"
        speak("Toutes les lumières du $room sont $action")
    }

    fun toggleAllLights(on: Boolean) {
        repository.toggleAllLights(on)
        speak(if (on) "Toutes les lumières allumées" else "Toutes les lumières éteintes")
    }

    // ═══════════════════════════════════════════════════════════════════════
    // MODULE 2 — GARAGE
    // ═══════════════════════════════════════════════════════════════════════

    fun openGarageWithPassword(password: String) {
        viewModelScope.launch {
            val result = repository.openGarageWithPassword(password)
            _garageResult.emit(result)
            when (result) {
                is GaragePasswordResult.SUCCESS ->
                    speak("Mot de passe correct. Ouverture du garage.")
                is GaragePasswordResult.WRONG_PASSWORD ->
                    speak("Mot de passe incorrect. ${result.remainingAttempts} tentatives restantes.")
                is GaragePasswordResult.LOCKED_OUT ->
                    speak("Système verrouillé. Réessayez dans ${result.remainingSeconds / 60} minutes.")
            }
        }
    }

    fun closeGarage() {
        repository.closeGarage()
        speak("Fermeture du garage")
    }

    fun updateGaragePassword(newPass: String) {
        repository.updateGaragePassword(newPass)
    }

    // ═══════════════════════════════════════════════════════════════════════
    // MODULE 3 — CLIMATIQUE
    // ═══════════════════════════════════════════════════════════════════════

    fun setFan(on: Boolean) {
        repository.setFan(on)
        speak(if (on) "Ventilateur activé" else "Ventilateur éteint")
    }

    fun setFanSpeed(speed: FanSpeed) {
        repository.setFanSpeed(speed)
        val label = when (speed) {
            FanSpeed.LOW    -> "faible"
            FanSpeed.MEDIUM -> "moyen"
            FanSpeed.HIGH   -> "fort"
        }
        speak("Vitesse du ventilateur réglée sur $label")
    }

    fun setFanAutoMode(on: Boolean) {
        repository.setFanAutoMode(on)
        speak(if (on) "Mode automatique activé" else "Mode automatique désactivé")
    }

    // ═══════════════════════════════════════════════════════════════════════
    // MODULE 4 — MOUVEMENT
    // ═══════════════════════════════════════════════════════════════════════

    fun setMotionSensitivity(zoneId: String, level: Int) {
        repository.setMotionSensitivity(zoneId, level)
    }

    fun setMotionTimeout(zoneId: String, minutes: Int) {
        repository.setMotionTimeout(zoneId, minutes)
    }

    // ═══════════════════════════════════════════════════════════════════════
    // MODULE 5 — ABSENCE
    // ═══════════════════════════════════════════════════════════════════════

    fun setAbsenceMode(active: Boolean) {
        repository.setAbsenceMode(active)
        speak(if (active) "Mode absence activé. Maison sécurisée." else "Mode absence désactivé. Bienvenue !")
    }

    // ═══════════════════════════════════════════════════════════════════════
    // MODULE 6 — ARROSAGE
    // ═══════════════════════════════════════════════════════════════════════

    fun setIrrigation(on: Boolean) {
        repository.setIrrigation(on)
        speak(if (on) "Arrosage des plantes activé" else "Arrosage arrêté")
    }

    // ═══════════════════════════════════════════════════════════════════════
    // MODULE 7 — PORTE D'ACCÈS
    // ═══════════════════════════════════════════════════════════════════════

    fun setDoor(open: Boolean) {
        repository.setDoor(open)
        speak(if (open) "Ouverture de la porte" else "Fermeture de la porte")
    }

    // ── TTS Helper ─────────────────────────────────────────────────────────

    private fun speak(message: String) {
        viewModelScope.launch { _ttsMessage.emit(message) }
    }
}

