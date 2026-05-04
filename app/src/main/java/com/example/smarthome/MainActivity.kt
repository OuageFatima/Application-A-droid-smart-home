package com.example.smarthome

import android.content.Intent
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.view.Menu
import android.view.MenuItem
import android.widget.Toast
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.navigation.NavController
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.ui.AppBarConfiguration
import androidx.navigation.ui.setupActionBarWithNavController
import androidx.navigation.ui.setupWithNavController
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.example.smarthome.R
import com.example.smarthome.data.model.VoiceAction
import com.example.smarthome.databinding.ActivityMainBinding
import com.example.smarthome.service.VoiceCommandHandler
import com.example.smarthome.viewmodel.HomeViewModel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var navController: NavController
    private lateinit var voiceHandler: VoiceCommandHandler
    private var tts: TextToSpeech? = null

    // ── CHANGEMENT 1 : listener TTS séparé ────────────────────────────────
    private val ttsListener = TextToSpeech.OnInitListener { status ->
        if (status == TextToSpeech.SUCCESS) {
            tts?.language = Locale.FRENCH
        }
    }

    private val viewModel: HomeViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setSupportActionBar(binding.toolbar)

        // ── Navigation ─────────────────────────────────────────────────────
        val navHost = supportFragmentManager.findFragmentById(R.id.nav_host_fragment) as NavHostFragment
        navController = navHost.navController

        val topLevelDest = setOf(
            R.id.dashboardFragment, R.id.lightingFragment,
            R.id.climateFragment,   R.id.securityFragment,
            R.id.settingsFragment
        )
        val appBarConfig = AppBarConfiguration(topLevelDest)
        setupActionBarWithNavController(navController, appBarConfig)
        binding.bottomNavigation.setupWithNavController(navController)

        // ── CHANGEMENT 2 : utiliser ttsListener au lieu de this ────────────
        tts = TextToSpeech(this, ttsListener)

        // ── Commandes vocales ──────────────────────────────────────────────
        voiceHandler = VoiceCommandHandler(this).also {
            it.init()
            it.onCommandRecognized = { cmd -> handleVoiceCommand(cmd.raw, cmd.action, cmd.target, cmd.value) }
            it.onListeningStarted  = { showToast("🎙️ J'écoute…") }
            it.onError             = { msg -> showToast(msg) }
        }

        // ── FAB microphone ─────────────────────────────────────────────────
        binding.fabMic.setOnClickListener { voiceHandler.startListening() }

        // ── Observateurs ───────────────────────────────────────────────────
        observeAlerts()
        observeTts()
        observeConnection()

        // ── Connexion MQTT ─────────────────────────────────────────────────
        val brokerUrl = getPreferences(MODE_PRIVATE).getString("broker_url", "tcp://192.168.1.100:1883")!!
        viewModel.connect(brokerUrl)

        handleIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent) {
        val cmd = voiceHandler.handleAppActionIntent(intent) ?: return
        handleVoiceCommand(cmd.raw, cmd.action, cmd.target, cmd.value)
    }

    // ── Traitement commande vocale ─────────────────────────────────────────

    private fun handleVoiceCommand(raw: String, action: VoiceAction, target: String?, value: String?) {
        when (action) {
            VoiceAction.LIGHT_ON -> {
                if (target == "all") viewModel.toggleAllLights(true)
                else viewModel.toggleRoomLights(target ?: "", true)
            }
            VoiceAction.LIGHT_OFF -> {
                if (target == "all") viewModel.toggleAllLights(false)
                else viewModel.toggleRoomLights(target ?: "", false)
            }
            VoiceAction.ROOM_LIGHTS_ON   -> viewModel.toggleRoomLights(target ?: "", true)
            VoiceAction.ROOM_LIGHTS_OFF  -> viewModel.toggleRoomLights(target ?: "", false)
            VoiceAction.GARAGE_OPEN      -> {
                if (value != null) viewModel.openGarageWithPassword(value)
                else showGaragePasswordDialog()
            }
            VoiceAction.GARAGE_CLOSE     -> viewModel.closeGarage()
            VoiceAction.FAN_ON           -> viewModel.setFan(true)
            VoiceAction.FAN_OFF          -> viewModel.setFan(false)
            VoiceAction.ABSENCE_ON       -> viewModel.setAbsenceMode(true)
            VoiceAction.ABSENCE_OFF      -> viewModel.setAbsenceMode(false)
            VoiceAction.IRRIGATION_START -> viewModel.setIrrigation(true)
            VoiceAction.IRRIGATION_STOP  -> viewModel.setIrrigation(false)
            VoiceAction.DOOR_OPEN        -> viewModel.setDoor(true)
            VoiceAction.DOOR_CLOSE       -> viewModel.setDoor(false)
            VoiceAction.UNKNOWN          -> speak("Commande non reconnue : $raw")
        }
    }

    // ── Dialog mot de passe garage ─────────────────────────────────────────

    private fun showGaragePasswordDialog() {
        val input = android.widget.EditText(this).apply {
            hint = "Mot de passe vocal"
            inputType = android.text.InputType.TYPE_CLASS_TEXT or
                    android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        MaterialAlertDialogBuilder(this)
            .setTitle("🔐 Mot de passe Garage")
            .setView(input)
            .setPositiveButton("Valider") { _, _ ->
                viewModel.openGarageWithPassword(input.text.toString())
            }
            .setNegativeButton("Annuler", null)
            .show()
    }

    // ── Observateurs ──────────────────────────────────────────────────────

    private fun observeAlerts() {
        lifecycleScope.launch {
            viewModel.alerts.collectLatest { message ->
                Snackbar.make(binding.root, message, Snackbar.LENGTH_LONG)
                    .setAction("OK") {}
                    .show()
                speak(message.replace(Regex("[🚨⚠️🔒🏠🌡️]"), ""))
                sendNotification(message)
            }
        }
    }

    private fun observeTts() {
        lifecycleScope.launch {
            viewModel.ttsMessage.collectLatest { message -> speak(message) }
        }
    }

    private fun observeConnection() {
        lifecycleScope.launch {
            viewModel.connectionState.collectLatest { connected ->
                val icon = if (connected) "🟢" else "🔴"
                supportActionBar?.subtitle = "$icon ${if (connected) "Connecté" else "Déconnecté"}"
            }
        }
    }

    // ── TTS ───────────────────────────────────────────────────────────────
    // CHANGEMENT 3 : onInit() supprimée car remplacée par ttsListener

    fun speak(text: String) {
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, null)
    }

    // ── Notifications locales ──────────────────────────────────────────────

    private fun sendNotification(message: String) {
        val channelId = "smarthome_alerts"
        val nm = getSystemService(NOTIFICATION_SERVICE) as android.app.NotificationManager
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            val channel = android.app.NotificationChannel(
                channelId, "Alertes Maison",
                android.app.NotificationManager.IMPORTANCE_HIGH
            )
            nm.createNotificationChannel(channel)
        }
        val notif = androidx.core.app.NotificationCompat.Builder(this, channelId)
            .setSmallIcon(R.drawable.ic_home)
            .setContentTitle("Smart Home")
            .setContentText(message)
            .setPriority(androidx.core.app.NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()
        nm.notify(System.currentTimeMillis().toInt(), notif)
    }

    override fun onSupportNavigateUp() = navController.navigateUp() || super.onSupportNavigateUp()

    override fun onDestroy() {
        voiceHandler.destroy()
        tts?.shutdown()
        super.onDestroy()
    }

    private fun showToast(msg: String) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.main_menu, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            R.id.action_settings -> { navController.navigate(R.id.settingsFragment); true }
            else -> super.onOptionsItemSelected(item)
        }
    }
}