package com.example.smarthome.UI.dashboard
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.example.smarthome.R
import com.example.smarthome.data.model.ClimateAlert
import com.example.smarthome.data.model.GasAlertLevel
import com.example.smarthome.data.model.GarageState
import com.example.smarthome.databinding.FragmentDashboardBinding
import com.example.smarthome.viewmodel.HomeViewModel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
class DashboardFragment : Fragment() {
    private var _binding: FragmentDashboardBinding? = null
    private val binding get() = _binding!!
    private val viewModel: HomeViewModel by activityViewModels()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentDashboardBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // ── Navigation cards ───────────────────────────────────────────────
        binding.cardLighting.setOnClickListener  { findNavController().navigate(R.id.lightingFragment) }
        binding.cardClimate.setOnClickListener   { findNavController().navigate(R.id.climateFragment) }
        binding.cardSecurity.setOnClickListener  { findNavController().navigate(R.id.securityFragment) }
        binding.cardGarage.setOnClickListener    { findNavController().navigate(R.id.garageFragment) }
        binding.cardAbsence.setOnClickListener   { findNavController().navigate(R.id.absenceFragment) }
        binding.cardIrrigation.setOnClickListener{ findNavController().navigate(R.id.irrigationFragment) }

        // ── Mode absence rapide ────────────────────────────────────────────
        binding.switchAbsence.setOnCheckedChangeListener { _, checked ->
            viewModel.setAbsenceMode(checked)
        }

        // ── Observateurs ──────────────────────────────────────────────────
        observeState()
    }

    private fun observeState() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewModel.homeState.collectLatest { state ->

                // Température et humidité
                binding.tvTemperature.text = "%.1f°C".format(state.climate.temperature)
                binding.tvHumidity.text    = "%.0f%%".format(state.climate.humidity)

                // Taux de gaz
                binding.tvGasLevel.text = "${state.gas.levelPpm.toInt()} ppm"
                binding.tvGasLevel.setTextColor(
                    when (state.gas.alertLevel) {
                        GasAlertLevel.NORMAL   -> requireContext().getColor(R.color.success_green)
                        GasAlertLevel.LOW      -> requireContext().getColor(R.color.warning_orange)
                        GasAlertLevel.CRITICAL -> requireContext().getColor(R.color.error_red)
                    }
                )

                // Alerte climatique
                binding.ivTempAlert.visibility = if (state.climate.alertType != ClimateAlert.NORMAL)
                    View.VISIBLE else View.GONE

                // Garage
                binding.tvGarageStatus.text = when (state.garage.state) {
                    GarageState.OPEN    -> "Ouvert"
                    GarageState.CLOSED  -> "Fermé"
                    GarageState.MOVING  -> "En mouvement…"
                    GarageState.UNKNOWN -> "Inconnu"
                }

                // Lumières allumées
                val totalLights = state.rooms.sumOf { it.lights.size }
                val onLights    = state.rooms.sumOf { r -> r.lights.count { it.isOn } }
                binding.tvLightsStatus.text = "$onLights / $totalLights allumées"

                // Mode absence
                binding.switchAbsence.isChecked = state.absence.isActive

                // Ventilateur
                binding.tvFanStatus.text = if (state.climate.isFanOn) "ON" else "OFF"

                // Arrosage
                binding.tvIrrigationStatus.text = if (state.irrigation.isActive) "Actif" else "Arrêté"

                // Mouvement détecté
                val detected = state.motionZones.any { it.isDetected }
                binding.ivMotionIndicator.setImageResource(
                    if (detected) R.drawable.ic_motion_active else R.drawable.ic_motion_idle
                )
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}