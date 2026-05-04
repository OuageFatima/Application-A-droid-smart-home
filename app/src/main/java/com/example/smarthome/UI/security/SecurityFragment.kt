package com.example.smarthome.UI.security
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.lifecycleScope
import com.example.smarthome.data.model.GasAlertLevel
import com.example.smarthome.databinding.FragmentSecurityBinding
import com.example.smarthome.viewmodel.HomeViewModel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
class SecurityFragment: Fragment() {
    private var _binding: FragmentSecurityBinding? = null
    private val binding get() = _binding!!
    private val viewModel: HomeViewModel by activityViewModels()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentSecurityBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // ── Porte d'accès ──────────────────────────────────────────────────
        binding.btnOpenDoor.setOnClickListener  { viewModel.setDoor(true) }
        binding.btnCloseDoor.setOnClickListener { viewModel.setDoor(false) }

        // ── Capteurs PIR – sensibilité ─────────────────────────────────────
        binding.seekBarSensitivity.addOnChangeListener { _, value, fromUser ->
            if (fromUser) {
                val level = value.toInt().coerceIn(1, 3)
                // Appliquer à toutes les zones (simplifié)
                viewModel.homeState.value.motionZones.forEach { zone ->
                    viewModel.setMotionSensitivity(zone.id, level)
                }
                binding.tvSensitivityLabel.text = when (level) {
                    1 -> "Faible"
                    2 -> "Moyen"
                    else -> "Élevé"
                }
            }
        }

        // ── Délai extinction lumière ────────────────────────────────────────
        binding.seekBarTimeout.addOnChangeListener { _, value, fromUser ->
            if (fromUser) {
                val minutes = value.toInt()
                viewModel.homeState.value.motionZones.forEach { zone ->
                    viewModel.setMotionTimeout(zone.id, minutes)
                }
                binding.tvTimeoutLabel.text = "$minutes min"
            }
        }

        observeState()
    }

    private fun observeState() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewModel.homeState.collectLatest { state ->

                // ── Gaz ────────────────────────────────────────────────────
                binding.tvGasPpm.text = "${state.gas.levelPpm.toInt()} ppm"
                val (gasColor, gasMsg) = when (state.gas.alertLevel) {
                    GasAlertLevel.NORMAL   -> 0xFF4CAF50.toInt() to "Normal ✅"
                    GasAlertLevel.LOW      -> 0xFFFF9800.toInt() to "Alerte faible ⚠️"
                    GasAlertLevel.CRITICAL -> 0xFFF44336.toInt() to "CRITIQUE 🚨"
                }
                binding.tvGasStatus.setTextColor(gasColor)
                binding.tvGasStatus.text = gasMsg
                binding.progressGas.progress = state.gas.levelPpm.toInt().coerceIn(0, 1000)

                // ── Porte ──────────────────────────────────────────────────
                binding.tvDoorStatus.text = if (state.door.isOpen) "Ouverte 🔓" else "Fermée 🔒"
                binding.btnOpenDoor.isEnabled  = !state.door.isOpen
                binding.btnCloseDoor.isEnabled = state.door.isOpen

                // ── Mouvement ──────────────────────────────────────────────
                state.motionZones.forEachIndexed { i, zone ->
                    when (i) {
                        0 -> {
                            binding.tvZone1Name.text = zone.name
                            binding.ivZone1.setImageResource(
                                if (zone.isDetected) com.example.smarthome.R.drawable.ic_motion_active
                                else com.example.smarthome.R.drawable.ic_motion_idle
                            )
                        }
                        1 -> {
                            binding.tvZone2Name.text = zone.name
                            binding.ivZone2.setImageResource(
                                if (zone.isDetected) com.example.smarthome.R.drawable.ic_motion_active
                                else com.example.smarthome.R.drawable.ic_motion_idle
                            )
                        }
                        2 -> {
                            binding.tvZone3Name.text = zone.name
                            binding.ivZone3.setImageResource(
                                if (zone.isDetected) com.example.smarthome.R.drawable.ic_motion_active
                                else com.example.smarthome.R.drawable.ic_motion_idle
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}

