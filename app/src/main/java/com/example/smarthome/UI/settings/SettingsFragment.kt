package com.example.smarthome.UI.settings
import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import com.example.smarthome.databinding.FragmentSettingsBinding
import com.example.smarthome.viewmodel.HomeViewModel
class SettingsFragment : Fragment(){
    private var _binding: FragmentSettingsBinding? = null
    private val binding get() = _binding!!
    private val viewModel: HomeViewModel by activityViewModels()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentSettingsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val prefs = requireActivity().getPreferences(Context.MODE_PRIVATE)

        // ── Pré-remplir avec valeurs sauvegardées ──────────────────────────
        binding.etBrokerUrl.setText(prefs.getString("broker_url", "tcp://192.168.1.100:1883"))
        binding.etMqttUser.setText(prefs.getString("mqtt_user", ""))
        binding.etMqttPassword.setText(prefs.getString("mqtt_password", ""))
        binding.etAutoThreshold.setText(prefs.getString("auto_threshold", "28"))

        // ── Sauvegarder les paramètres MQTT ───────────────────────────────
        binding.btnSaveMqtt.setOnClickListener {
            val url  = binding.etBrokerUrl.text.toString().trim()
            val user = binding.etMqttUser.text.toString().trim()
            val pass = binding.etMqttPassword.text.toString().trim()

            if (url.isEmpty()) {
                binding.tilBrokerUrl.error = "URL du broker requise"
                return@setOnClickListener
            }

            prefs.edit()
                .putString("broker_url", url)
                .putString("mqtt_user", user)
                .putString("mqtt_password", pass)
                .apply()

            viewModel.connect(url, user, pass)
            Toast.makeText(requireContext(), "✅ Paramètres MQTT sauvegardés et reconnexion…", Toast.LENGTH_SHORT).show()
        }

        // ── Changer le mot de passe garage ────────────────────────────────
        binding.btnSaveGaragePassword.setOnClickListener {
            val currentPass = binding.etCurrentPassword.text.toString()
            val newPass     = binding.etNewPassword.text.toString()
            val confirmPass = binding.etConfirmPassword.text.toString()

            if (newPass != confirmPass) {
                binding.tilConfirmPassword.error = "Les mots de passe ne correspondent pas"
                return@setOnClickListener
            }
            if (newPass.length < 4) {
                binding.tilNewPassword.error = "Mot de passe trop court (min 4 caractères)"
                return@setOnClickListener
            }

            viewModel.updateGaragePassword(newPass)
            binding.etCurrentPassword.text?.clear()
            binding.etNewPassword.text?.clear()
            binding.etConfirmPassword.text?.clear()
            Toast.makeText(requireContext(), "✅ Mot de passe garage mis à jour", Toast.LENGTH_SHORT).show()
        }

        // ── Seuil automatique ventilateur ─────────────────────────────────
        binding.btnSaveClimate.setOnClickListener {
            val threshold = binding.etAutoThreshold.text.toString().toFloatOrNull()
            if (threshold == null || threshold < 15f || threshold > 40f) {
                binding.tilAutoThreshold.error = "Seuil invalide (15°C – 40°C)"
                return@setOnClickListener
            }
            prefs.edit().putString("auto_threshold", threshold.toString()).apply()
            Toast.makeText(requireContext(), "✅ Seuil climatique sauvegardé", Toast.LENGTH_SHORT).show()
        }

        // ── Infos connexion ────────────────────────────────────────────────
        binding.btnTestConnection.setOnClickListener {
            val connected = viewModel.repository.mqttManager.isConnected()
            val msg = if (connected) "🟢 Connecté au broker" else "🔴 Non connecté"
            Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}

