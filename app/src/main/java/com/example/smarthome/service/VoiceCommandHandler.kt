package com.example.smarthome.service
import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import com.example.smarthome.data.model.VoiceAction
import com.example.smarthome.data.model.VoiceCommand
import java.util.Locale

/**
 * Gère la reconnaissance vocale via Android SpeechRecognizer.
 * Compatible Google Assistant App Actions (intent reçu dans MainActivity).
 */
class VoiceCommandHandler (private val activity: Activity){
    private val TAG = "VoiceCommandHandler"
    private var speechRecognizer: SpeechRecognizer? = null
    var onCommandRecognized: ((VoiceCommand) -> Unit)? = null
    var onListeningStarted: (() -> Unit)? = null
    var onError: ((String) -> Unit)? = null

    // ── Initialisation ─────────────────────────────────────────────────────

    fun init() {
        if (!SpeechRecognizer.isRecognitionAvailable(activity)) {
            onError?.invoke("Reconnaissance vocale non disponible")
            return
        }
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(activity)
        speechRecognizer?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) { onListeningStarted?.invoke() }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}

            override fun onError(error: Int) {
                val msg = when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH    -> "Commande non reconnue"
                    SpeechRecognizer.ERROR_NETWORK     -> "Erreur réseau"
                    SpeechRecognizer.ERROR_AUDIO       -> "Erreur audio"
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Délai dépassé, réessayez"
                    else -> "Erreur reconnaissance ($error)"
                }
                onError?.invoke(msg)
            }

            override fun onResults(results: Bundle?) {
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val rawText = matches?.firstOrNull() ?: return
                Log.d(TAG, "Reconnu: $rawText")
                val command = parseCommand(rawText)
                onCommandRecognized?.invoke(command)
            }

            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
    }

    // ── Démarrer l'écoute ──────────────────────────────────────────────────

    fun startListening() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.FRENCH.toString())
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "fr-FR")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Parlez maintenant...")
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
        }
        speechRecognizer?.startListening(intent)
    }

    fun stopListening() { speechRecognizer?.stopListening() }

    fun destroy() {
        speechRecognizer?.destroy()
        speechRecognizer = null
    }

    // ── Parsing des commandes vocales ───────────────────────────────────────

    fun parseCommand(text: String): VoiceCommand {
        val lower = text.lowercase(Locale.FRENCH).trim()

        // ── Absence ──────────────────────────────────────────────────
        if (lower.contains("mode absence") || lower.contains("je pars") || lower.contains("activer absence")) {
            return VoiceCommand(text, VoiceAction.ABSENCE_ON)
        }
        if (lower.contains("désactiver absence") || lower.contains("je suis rentré") || lower.contains("retour maison")) {
            return VoiceCommand(text, VoiceAction.ABSENCE_OFF)
        }

        // ── Arrosage ─────────────────────────────────────────────────
        if (lower.contains("arrose les plantes") || lower.contains("activer arrosage") || lower.contains("arrose")) {
            return VoiceCommand(text, VoiceAction.IRRIGATION_START)
        }
        if (lower.contains("arrête l'arrosage") || lower.contains("stop arrosage") || lower.contains("arrêter arrosage")) {
            return VoiceCommand(text, VoiceAction.IRRIGATION_STOP)
        }

        // ── Garage ───────────────────────────────────────────────────
        if (lower.contains("ouvre le garage") || lower.contains("ouvrir le garage")) {
            // La valeur contiendra le mot de passe si inclus dans la commande
            val password = extractPassword(lower)
            return VoiceCommand(text, VoiceAction.GARAGE_OPEN, "garage", password)
        }
        if (lower.contains("ferme le garage") || lower.contains("fermer le garage")) {
            return VoiceCommand(text, VoiceAction.GARAGE_CLOSE)
        }

        // ── Ventilateur ──────────────────────────────────────────────
        if (lower.contains("allume le ventilateur") || lower.contains("active le ventilateur")) {
            return VoiceCommand(text, VoiceAction.FAN_ON)
        }
        if (lower.contains("éteins le ventilateur") || lower.contains("arrête le ventilateur")) {
            return VoiceCommand(text, VoiceAction.FAN_OFF)
        }

        // ── Porte ────────────────────────────────────────────────────
        if (lower.contains("ouvre la porte") || lower.contains("ouvrir la porte")) {
            return VoiceCommand(text, VoiceAction.DOOR_OPEN)
        }
        if (lower.contains("ferme la porte") || lower.contains("fermer la porte") || lower.contains("verrouille la porte")) {
            return VoiceCommand(text, VoiceAction.DOOR_CLOSE)
        }

        // ── Lumières par pièce ────────────────────────────────────────
        val roomMap = mapOf(
            "salon"         to "salon",
            "chambre"       to "chambre",
            "cuisine"       to "cuisine",
            "salle de bain" to "salle_de_bain",
            "garage"        to "garage",
            "jardin"        to "jardin"
        )
        for ((keyword, roomId) in roomMap) {
            if (lower.contains(keyword)) {
                if (lower.contains("allume") || lower.contains("ouvre") || lower.contains("active")) {
                    return VoiceCommand(text, VoiceAction.ROOM_LIGHTS_ON, roomId)
                }
                if (lower.contains("éteins") || lower.contains("ferme") || lower.contains("désactive")) {
                    return VoiceCommand(text, VoiceAction.ROOM_LIGHTS_OFF, roomId)
                }
            }
        }

        // ── Toutes les lumières ───────────────────────────────────────
        if (lower.contains("toutes les lumières") || lower.contains("toutes lumières")) {
            if (lower.contains("allume") || lower.contains("active")) {
                return VoiceCommand(text, VoiceAction.LIGHT_ON, "all")
            }
            if (lower.contains("éteins") || lower.contains("éteindre")) {
                return VoiceCommand(text, VoiceAction.LIGHT_OFF, "all")
            }
        }

        return VoiceCommand(text, VoiceAction.UNKNOWN)
    }

    // Extrait un mot de passe potentiel depuis la commande vocale
    private fun extractPassword(text: String): String? {
        val keywords = listOf("mot de passe", "code", "password")
        for (kw in keywords) {
            val idx = text.indexOf(kw)
            if (idx >= 0) {
                return text.substring(idx + kw.length).trim().replace(" ", "")
            }
        }
        return null
    }

    // ── Google App Actions — traitement des intents ─────────────────────────

    /**
     * Appeler depuis MainActivity.onNewIntent() pour traiter les intents
     * Google Assistant App Actions.
     */
    fun handleAppActionIntent(intent: Intent): VoiceCommand? {
        val action = intent.action ?: return null
        val query  = intent.getStringExtra("query") ?: return null
        Log.d(TAG, "App Action reçu: action=$action, query=$query")
        return parseCommand(query)
    }
}