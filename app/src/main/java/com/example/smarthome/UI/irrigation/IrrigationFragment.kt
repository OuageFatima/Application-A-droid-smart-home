package com.example.smarthome.UI.irrigation
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.lifecycleScope
import com.example.smarthome.databinding.FragmentIrrigationBinding
import com.example.smarthome.viewmodel.HomeViewModel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
class IrrigationFragment : Fragment() {

    private var _binding: FragmentIrrigationBinding? = null
    private val binding get() = _binding!!
    private val viewModel: HomeViewModel by activityViewModels()

    // Chronomètre d'arrosage
    private var irrigationStartTime = 0L
    private val handler = Handler(Looper.getMainLooper())
    private val timerRunnable = object : Runnable {
        override fun run() {
            val elapsed = (System.currentTimeMillis() - irrigationStartTime) / 1000
            val min = elapsed / 60
            val sec = elapsed % 60
            binding.tvIrrigationTimer.text = "Durée : %02d:%02d".format(min, sec)
            handler.postDelayed(this, 1000)
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentIrrigationBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // ── Bouton Arroser ─────────────────────────────────────────────────
        binding.btnStartIrrigation.setOnClickListener {
            viewModel.setIrrigation(true)
        }

        // ── Bouton Arrêter ─────────────────────────────────────────────────
        binding.btnStopIrrigation.setOnClickListener {
            viewModel.setIrrigation(false)
        }

        observeState()
    }

    private fun observeState() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewModel.homeState.collectLatest { state ->
                val active = state.irrigation.isActive

                // Mise à jour boutons
                binding.btnStartIrrigation.isEnabled = !active
                binding.btnStopIrrigation.isEnabled  = active

                // Icône et statut
                if (active) {
                    binding.tvIrrigationStatus.text = "💧 Arrosage en cours…"
                    binding.tvIrrigationStatus.setTextColor(
                        requireContext().getColor(com.example.smarthome.R.color.info_blue)
                    )
                    binding.ivIrrigationIcon.setImageResource(
                        com.example.smarthome.R.drawable.ic_irrigation_active
                    )
                    binding.progressIrrigation.visibility = View.VISIBLE
                    // Démarrer le chronomètre si pas encore démarré
                    if (irrigationStartTime == 0L) {
                        irrigationStartTime = System.currentTimeMillis()
                        handler.post(timerRunnable)
                    }
                } else {
                    binding.tvIrrigationStatus.text = "Arrosage arrêté"
                    binding.tvIrrigationStatus.setTextColor(
                        requireContext().getColor(com.example.smarthome.R.color.success_green)
                    )
                    binding.ivIrrigationIcon.setImageResource(
                        com.example.smarthome.R.drawable.ic_irrigation
                    )
                    binding.progressIrrigation.visibility = View.INVISIBLE
                    // Arrêter le chronomètre
                    handler.removeCallbacks(timerRunnable)
                    irrigationStartTime = 0L
                    binding.tvIrrigationTimer.text = "Durée : 00:00"
                }
            }
        }
    }

    override fun onDestroyView() {
        handler.removeCallbacks(timerRunnable)
        super.onDestroyView()
        _binding = null
    }
}