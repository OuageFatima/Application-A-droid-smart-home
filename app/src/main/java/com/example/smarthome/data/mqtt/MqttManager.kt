package com.example.smarthome.data.mqtt

import android.content.Context
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import org.eclipse.paho.client.mqttv3.*
import org.eclipse.paho.client.mqttv3.persist.MemoryPersistence

data class MqttMessage(val topic: String, val payload: String)

data class MqttConfig(
    val brokerUrl: String = "tcp://192.168.1.100:1883",  // IP de votre broker Mosquitto
    val clientId: String = "SmartHome_Android",
    val username: String = "",
    val password: String = "",
    val keepAlive: Int = 60,
    val qos: Int = 1
)
class MqttManager(private val context: Context) {
    private val TAG = "MqttManager"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var client: MqttClient? = null
    private var config: MqttConfig = MqttConfig()

    // Flux d'état de connexion
    private val _connectionState = MutableStateFlow(false)
    val connectionState: StateFlow<Boolean> = _connectionState

    // Flux des messages reçus
    private val _incomingMessages = MutableSharedFlow<MqttMessage>(replay = 0, extraBufferCapacity = 64)
    val incomingMessages: SharedFlow<MqttMessage> = _incomingMessages

    // ── Connexion ───────────────────────────────────────────────────────────

    fun connect(mqttConfig: MqttConfig = config) {
        this.config = mqttConfig
        scope.launch {
            try {
                client?.disconnect()
                client = MqttClient(mqttConfig.brokerUrl, mqttConfig.clientId, MemoryPersistence())

                val options = MqttConnectOptions().apply {
                    isCleanSession = true
                    keepAliveInterval = mqttConfig.keepAlive
                    isAutomaticReconnect = true
                    connectionTimeout = 10
                    if (mqttConfig.username.isNotEmpty()) {
                        userName = mqttConfig.username
                        password = mqttConfig.password.toCharArray()
                    }
                    // Last Will: notifie la maison si l'app se déconnecte
                    setWill("home/app/status", "OFFLINE".toByteArray(), 1, true)
                }

                client?.setCallback(object : MqttCallback {
                    override fun connectionLost(cause: Throwable?) {
                        Log.w(TAG, "Connexion MQTT perdue: ${cause?.message}")
                        _connectionState.value = false
                    }

                    override fun messageArrived(topic: String, message: org.eclipse.paho.client.mqttv3.MqttMessage) {
                        val payload = String(message.payload)
                        Log.d(TAG, "Reçu [$topic] → $payload")
                        scope.launch {
                            _incomingMessages.emit(MqttMessage(topic, payload))
                        }
                    }

                    override fun deliveryComplete(token: IMqttDeliveryToken?) {}
                })

                client?.connect(options)
                _connectionState.value = true
                Log.i(TAG, "Connecté au broker ${mqttConfig.brokerUrl}")

                // S'abonner à tous les topics de la maison
                client?.subscribe(MqttTopics.ALL_TOPICS, mqttConfig.qos)
                // Publier statut en ligne
                publish("home/app/status", "ONLINE", retained = true)

            } catch (e: MqttException) {
                Log.e(TAG, "Erreur connexion MQTT: ${e.message}")
                _connectionState.value = false
            }
        }
    }

    fun disconnect() {
        scope.launch {
            try {
                publish("home/app/status", "OFFLINE", retained = true)
                client?.disconnect()
                _connectionState.value = false
                Log.i(TAG, "Déconnecté du broker")
            } catch (e: MqttException) {
                Log.e(TAG, "Erreur déconnexion: ${e.message}")
            }
        }
    }

    // ── Publication ─────────────────────────────────────────────────────────

    fun publish(topic: String, payload: String, qos: Int = config.qos, retained: Boolean = false) {
        scope.launch {
            try {
                if (client?.isConnected == true) {
                    val message = org.eclipse.paho.client.mqttv3.MqttMessage(payload.toByteArray()).apply {
                        this.qos = qos
                        isRetained = retained
                    }
                    client?.publish(topic, message)
                    Log.d(TAG, "Publié [$topic] → $payload")
                } else {
                    Log.w(TAG, "Non connecté, impossible de publier [$topic]")
                }
            } catch (e: MqttException) {
                Log.e(TAG, "Erreur publication: ${e.message}")
            }
        }
    }

    fun isConnected() = client?.isConnected == true
}

