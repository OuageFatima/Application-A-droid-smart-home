package com.example.smarthome.UI.absence
import androidx.fragment.app.Fragment
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.lifecycleScope
import com.example.smarthome.databinding.FragmentAbsenceBinding
import com.example.smarthome.viewmodel.HomeViewModel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import com.example.smarthome.R
class AbsenceFragment : Fragment() {

    private var _binding: FragmentAbsenceBinding? = null
    private val binding get() = _binding!!
    private val viewModel: HomeViewModel by activityViewModels()

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentAbsenceBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // ── Bouton Activer ─────────────────────────────────────────────────
        binding.btnActivateAbsence.setOnClickListener {
            viewModel.setAbsenceMode(true)
        }

        // ── Bouton Désactiver ──────────────────────────────────────────────
        binding.btnDeactivateAbsence.setOnClickListener {
            viewModel.setAbsenceMode(false)
        }

        // ── Switch rapide ──────────────────────────────────────────────────
        binding.switchAbsenceMain.setOnCheckedChangeListener { _, checked ->
            viewModel.setAbsenceMode(checked)
        }

        observeState()
    }

    private fun observeState() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewModel.homeState.collectLatest { state ->
                val active = state.absence.isActive

                // Synchroniser le switch sans déclencher le listener
                binding.switchAbsenceMain.setOnCheckedChangeListener(null)
                binding.switchAbsenceMain.isChecked = active
                binding.switchAbsenceMain.setOnCheckedChangeListener { _, checked ->
                    viewModel.setAbsenceMode(checked)
                }

                // Visuel statut
                if (active) {
                    binding.ivAbsenceIcon.setImageResource(com.example.smarthome.R.drawable.ic_absence_active)
                    binding.tvAbsenceStatus.text = "Mode Absence ACTIF"
                    binding.tvAbsenceStatus.setTextColor(requireContext().getColor(com.example.smarthome.R.color.warning_orange))
                    binding.tvAbsenceDescription.text =
                        "• Toutes les lumières sont éteintes\n" +
                                "• Fenêtres motorisées fermées\n" +
                                "• Garage fermé\n" +
                                "• Surveillance activée (alertes intrusion)"
                    binding.btnActivateAbsence.isEnabled   = false
                    binding.btnDeactivateAbsence.isEnabled = true
                    binding.cardAbsenceActions.setCardBackgroundColor(
                        requireContext().getColor(com.example.smarthome.R.color.absence_active_bg)
                    )
                } else {
                    binding.ivAbsenceIcon.setImageResource(com.example.smarthome.R.drawable.ic_home)
                    binding.tvAbsenceStatus.text = "Maison en mode Normal"
                    binding.tvAbsenceStatus.setTextColor(requireContext().getColor(com.example.smarthome.R.color.success_green))
                    binding.tvAbsenceDescription.text =
                        "• Contrôle manuel des lumières actif\n" +
                                "• Détection de mouvement standard\n" +
                                "• Accès garage normal"
                    binding.btnActivateAbsence.isEnabled   = true
                    binding.btnDeactivateAbsence.isEnabled = false
                    binding.cardAbsenceActions.setCardBackgroundColor(
                        requireContext().getColor(android.R.color.transparent)
                    )
                }

                // Statut des zones de mouvement (surveillance)
                binding.tvMotionZonesSummary.text = buildString {
                    state.motionZones.forEach { zone ->
                        val icon = if (zone.isDetected) "🔴" else "🟢"
                        append("$icon ${zone.name}  ")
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