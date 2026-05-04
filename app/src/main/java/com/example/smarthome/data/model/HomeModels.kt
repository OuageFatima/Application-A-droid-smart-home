package com.example.smarthome.data.model


// ── Éclairage ──────────────────────────────────────────────────────────────

data class Light(
    val id: String,
    val name: String,
    val room: String,
    var isOn: Boolean = false
)

data class Room(
    val id: String,
    val name: String,
    val lights: List<Light>
)

// ── Garage ─────────────────────────────────────────────────────────────────

enum class GarageState { OPEN, CLOSED, MOVING, UNKNOWN }
enum class LockState   { LOCKED, UNLOCKED }

data class GarageStatus(
    val state: GarageState = GarageState.UNKNOWN,
    val lockState: LockState = LockState.LOCKED,
    val failedAttempts: Int = 0,
    val isLockedOut: Boolean = false,
    val lockoutRemainingSeconds: Int = 0
)

// ── Gaz ────────────────────────────────────────────────────────────────────

enum class GasAlertLevel { NORMAL, LOW, CRITICAL }

data class GasData(
    val levelPpm: Float = 0f,
    val alertLevel: GasAlertLevel = GasAlertLevel.NORMAL
)

// ── Climatique ─────────────────────────────────────────────────────────────

enum class FanSpeed { LOW, MEDIUM, HIGH }

data class ClimateData(
    val temperature: Float = 0f,
    val humidity: Float = 0f,
    val isFanOn: Boolean = false,
    val fanSpeed: FanSpeed = FanSpeed.LOW,
    val isAutoMode: Boolean = false,
    val autoThreshold: Float = 28f,
    val alertType: ClimateAlert = ClimateAlert.NORMAL
)

enum class ClimateAlert { NORMAL, HIGH_TEMP, LOW_TEMP }

// ── Mouvement ──────────────────────────────────────────────────────────────

data class MotionZone(
    val id: String,
    val name: String,
    var isDetected: Boolean = false,
    var sensitivity: Int = 2,       // 1 faible / 2 moyen / 3 élevé
    var timeoutMinutes: Int = 5
)

// ── Mode Absence ───────────────────────────────────────────────────────────

data class AbsenceState(
    val isActive: Boolean = false
)

// ── Arrosage ───────────────────────────────────────────────────────────────

data class IrrigationState(
    val isActive: Boolean = false
)

// ── Porte ──────────────────────────────────────────────────────────────────

data class DoorState(
    val isOpen: Boolean = false
)

// ── État global de la maison ───────────────────────────────────────────────

data class HomeState(
    val rooms: List<Room> = defaultRooms(),
    val garage: GarageStatus = GarageStatus(),
    val gas: GasData = GasData(),
    val climate: ClimateData = ClimateData(),
    val motionZones: List<MotionZone> = defaultZones(),
    val absence: AbsenceState = AbsenceState(),
    val irrigation: IrrigationState = IrrigationState(),
    val door: DoorState = DoorState(),
    val isConnected: Boolean = false
)

// ── Commande vocale ────────────────────────────────────────────────────────

data class VoiceCommand(
    val raw: String,
    val action: VoiceAction,
    val target: String? = null,
    val value: String? = null
)

enum class VoiceAction {
    LIGHT_ON, LIGHT_OFF, ROOM_LIGHTS_ON, ROOM_LIGHTS_OFF,
    GARAGE_OPEN, GARAGE_CLOSE,
    FAN_ON, FAN_OFF,
    ABSENCE_ON, ABSENCE_OFF,
    IRRIGATION_START, IRRIGATION_STOP,
    DOOR_OPEN, DOOR_CLOSE,
    UNKNOWN
}

// ── Helpers ────────────────────────────────────────────────────────────────

fun defaultRooms() = listOf(
    Room("salon", "Salon", listOf(
        Light("l1", "Plafonnier", "salon"),
        Light("l2", "Lampe canapé", "salon")
    )),
    Room("chambre", "Chambre", listOf(
        Light("l3", "Plafonnier", "chambre"),
        Light("l4", "Chevet", "chambre")
    )),
    Room("cuisine", "Cuisine", listOf(
        Light("l5", "Plafonnier", "cuisine")
    )),
    Room("salle_de_bain", "Salle de bain", listOf(
        Light("l6", "Plafonnier", "salle_de_bain")
    ))
)

fun defaultZones() = listOf(
    MotionZone("salon", "Salon"),
    MotionZone("entree", "Entrée"),
    MotionZone("jardin", "Jardin")
)
