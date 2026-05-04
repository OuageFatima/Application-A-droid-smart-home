package com.example.smarthome.data.mqtt
/**
 * Centralise tous les topics MQTT utilisés dans l'application.
 * Convention : home/{module}/{action}
 *   /set  → commande envoyée vers ESP32
 *   /status → données reçues depuis ESP32
 */
object MqttTopics {
    // ── Éclairage ──────────────────────────────────────────────────────────
    // Contrôle individuel : home/lights/{room}/{lightId}/set  → "ON" | "OFF"
    fun lightSet(room: String, lightId: String) = "home/lights/$room/$lightId/set"
    fun lightStatus(room: String, lightId: String) = "home/lights/$room/$lightId/status"

    // Contrôle par pièce : home/lights/{room}/all/set → "ON" | "OFF"
    fun roomLightsSet(room: String) = "home/lights/$room/all/set"

    // ── Garage ─────────────────────────────────────────────────────────────
    const val GARAGE_PASSWORD_SET  = "home/garage/password/set"   // mot de passe vocal
    const val GARAGE_COMMAND_SET   = "home/garage/command/set"    // "OPEN" | "CLOSE"
    const val GARAGE_STATUS        = "home/garage/status"         // "OPEN"|"CLOSED"|"MOVING"
    const val GARAGE_LOCK_STATUS   = "home/garage/lock/status"    // "LOCKED" | "UNLOCKED"

    // ── Gaz ────────────────────────────────────────────────────────────────
    const val GAS_LEVEL            = "home/gas/level"             // valeur ppm
    const val GAS_ALERT            = "home/gas/alert"             // "NORMAL"|"LOW"|"CRITICAL"
    const val GAS_WINDOW_SET       = "home/gas/window/set"        // "OPEN" | "CLOSE"

    // ── Climatique ─────────────────────────────────────────────────────────
    const val CLIMATE_TEMPERATURE  = "home/climate/temperature"   // °C (float)
    const val CLIMATE_HUMIDITY     = "home/climate/humidity"      // % (float)
    const val CLIMATE_FAN_SET      = "home/climate/fan/set"       // "ON" | "OFF"
    const val CLIMATE_FAN_SPEED    = "home/climate/fan/speed/set" // "LOW"|"MEDIUM"|"HIGH"
    const val CLIMATE_FAN_AUTO     = "home/climate/fan/auto/set"  // "ON" | "OFF"
    const val CLIMATE_FAN_STATUS   = "home/climate/fan/status"    // état actuel ventilateur
    const val CLIMATE_TEMP_ALERT   = "home/climate/alert"         // "HIGH"|"LOW"|"NORMAL"

    // ── Mouvement ──────────────────────────────────────────────────────────
    fun motionDetected(zone: String) = "home/motion/$zone"        // "DETECTED"|"CLEAR"
    fun motionSensitivity(zone: String) = "home/motion/$zone/sensitivity/set" // 1|2|3
    fun motionTimeout(zone: String)    = "home/motion/$zone/timeout/set"      // minutes

    // ── Mode Absence ───────────────────────────────────────────────────────
    const val ABSENCE_SET          = "home/absence/set"           // "ON" | "OFF"
    const val ABSENCE_STATUS       = "home/absence/status"        // "ON" | "OFF"

    // ── Arrosage ───────────────────────────────────────────────────────────
    const val IRRIGATION_SET       = "home/irrigation/set"        // "ON" | "OFF"
    const val IRRIGATION_STATUS    = "home/irrigation/status"     // "ON" | "OFF"

    // ── Porte d'accès ──────────────────────────────────────────────────────
    const val DOOR_SET             = "home/door/set"              // "OPEN" | "CLOSE"
    const val DOOR_STATUS          = "home/door/status"           // "OPEN" | "CLOSED"

    // ── Confirmation vocale (TTS sur Android) ──────────────────────────────
    const val VOICE_CONFIRM        = "home/voice/confirm"         // message de confirmation

    // ── Wildcard pour souscription globale ─────────────────────────────────
    const val ALL_TOPICS           = "home/#"

    // Rooms disponibles
    val ROOMS = listOf("salon", "chambre", "cuisine", "salle_de_bain", "garage", "jardin")
}

