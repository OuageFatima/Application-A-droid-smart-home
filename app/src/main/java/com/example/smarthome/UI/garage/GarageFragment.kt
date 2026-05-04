package com.example.smarthome.UI.garage
import android.os.Bundle
import android.os.CountDownTimer
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.lifecycleScope
import com.example.smarthome.data.model.GarageState
import com.example.smarthome.data.repository.GaragePasswordResult
import com.example.smarthome.databinding.FragmentGarageBinding
import com.example.smarthome.viewmodel.HomeViewModel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
class GarageFragment: Fragment(){
    private var _binding: FragmentGarageBinding? = null
    private val binding get() = _binding!!
    private val viewModel: HomeViewModel by activityViewModels()
    private var lockoutTimer: CountDownTimer? = null

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentGarageBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // ── Boutons du clavier PIN ─────────────────────────────────────────
        setupPinPad()

        // ── Fermer garage ──────────────────────────────────────────────────
        binding.btnCloseGarage.setOnClickListener { viewModel.closeGarage() }

        // ── Observer résultats ─────────────────────────────────────────────
        observeGarageResult()
        observeGarageState()
    }

    private val enteredPin = StringBuilder()

    private fun setupPinPad() {
        val buttons = listOf(
            binding.btn0, binding.btn1, binding.btn2, binding.btn3,
            binding.btn4, binding.btn5, binding.btn6, binding.btn7,
            binding.btn8, binding.btn9
        )
        buttons.forEachIndexed { index, button ->
            button.setOnClickListener {
                if (enteredPin.length < 8) {
                    enteredPin.append(index)
                    binding.tvPinDisplay.text = "•".repeat(enteredPin.length)
                }
            }
        }
        binding.btnPinDelete.setOnClickListener {
            if (enteredPin.isNotEmpty()) {
                enteredPin.deleteCharAt(enteredPin.length - 1)
                binding.tvPinDisplay.text = "•".repeat(enteredPin.length)
            }
        }
        binding.btnPinConfirm.setOnClickListener {
            if (enteredPin.isNotEmpty()) {
                viewModel.openGarageWithPassword(enteredPin.toString())
                enteredPin.clear()
                binding.tvPinDisplay.text = ""
            }
        }
    }

    private fun observeGarageResult() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewModel.garageResult.collectLatest { result ->
                when (result) {
                    is GaragePasswordResult.SUCCESS -> {
                        binding.tvGarageMessage.setTextColor(0xFF4CAF50.toInt())
                        binding.tvGarageMessage.text = "✅ Accès accordé — Ouverture en cours"
                        setPinPadEnabled(true)
                    }
                    is GaragePasswordResult.WRONG_PASSWORD -> {
                        binding.tvGarageMessage.setTextColor(0xFFFF9800.toInt())
                        binding.tvGarageMessage.text =
                            "❌ Mot de passe incorrect (${result.remainingAttempts} tentatives restantes)"
                        // Animation shake
                        binding.tvPinDisplay.animate().translationX(10f).setDuration(50)
                            .withEndAction { binding.tvPinDisplay.animate().translationX(-10f).setDuration(50)
                                .withEndAction { binding.tvPinDisplay.animate().translationX(0f).start() }.start()
                            }.start()
                    }
                    is GaragePasswordResult.LOCKED_OUT -> {
                        binding.tvGarageMessage.setTextColor(0xFFF44336.toInt())
                        setPinPadEnabled(false)
                        startLockoutCountdown(result.remainingSeconds)
                    }
                }
            }
        }
    }

    private fun observeGarageState() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewModel.homeState.collectLatest { state ->
                val garage = state.garage

                // Indicateur visuel de l'état
                val (icon, label, color) = when (garage.state) {
                    GarageState.OPEN    -> Triple("🔓", "Ouvert",         0xFF4CAF50.toInt())
                    GarageState.CLOSED  -> Triple("🔒", "Fermé",          0xFF607D8B.toInt())
                    GarageState.MOVING  -> Triple("⚙️", "En mouvement…",  0xFFFF9800.toInt())
                    GarageState.UNKNOWN -> Triple("❓", "État inconnu",    0xFF9E9E9E.toInt())
                }
                binding.tvGarageStateIcon.text  = icon
                binding.tvGarageStateLabel.text = label
                binding.tvGarageStateLabel.setTextColor(color)

                // Boutons contextuels
                binding.btnCloseGarage.isEnabled  = garage.state == GarageState.OPEN
                binding.btnPinConfirm.isEnabled   = garage.state != GarageState.MOVING && !garage.isLockedOut

                // Animation en mouvement
                if (garage.state == GarageState.MOVING) {
                    binding.progressGarage.visibility = View.VISIBLE
                } else {
                    binding.progressGarage.visibility = View.GONE
                }
            }
        }
    }

    private fun startLockoutCountdown(seconds: Int) {
        lockoutTimer?.cancel()
        lockoutTimer = object : CountDownTimer(seconds * 1000L, 1000) {
            override fun onTick(millisUntilFinished: Long) {
                val remaining = millisUntilFinished / 1000
                val min = remaining / 60
                val sec = remaining % 60
                binding.tvGarageMessage.text = "🔒 Verrouillé — Réessayez dans %02d:%02d".format(min, sec)
            }
            override fun onFinish() {
                binding.tvGarageMessage.text = "Entrez votre mot de passe"
                setPinPadEnabled(true)
            }
        }.start()
    }

    private fun setPinPadEnabled(enabled: Boolean) {
        val btns = listOf(binding.btn0, binding.btn1, binding.btn2, binding.btn3,
            binding.btn4, binding.btn5, binding.btn6, binding.btn7,
            binding.btn8, binding.btn9, binding.btnPinConfirm, binding.btnPinDelete)
        btns.forEach { it.isEnabled = enabled }
        binding.btnPinConfirm.alpha = if (enabled) 1f else 0.4f
    }

    override fun onDestroyView() {
        lockoutTimer?.cancel()
        super.onDestroyView()
        _binding = null
    }
}

