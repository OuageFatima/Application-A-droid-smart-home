package com.example.smarthome.UI.climate
import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.lifecycleScope
import com.github.mikephil.charting.data.Entry
import com.github.mikephil.charting.data.LineData
import com.github.mikephil.charting.data.LineDataSet
import com.example.smarthome.data.model.ClimateAlert
import com.example.smarthome.data.model.FanSpeed
import com.example.smarthome.databinding.FragmentClimateBinding
import com.example.smarthome.viewmodel.HomeViewModel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
class ClimateFragment : Fragment() {
    private var _binding: FragmentClimateBinding? = null
    private val binding get() = _binding!!
    private val viewModel: HomeViewModel by activityViewModels()

    // Historique pour le graphique (max 20 points)
    private val tempHistory = mutableListOf<Entry>()
    private var pointCount = 0f

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentClimateBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupChart()
        setupControls()
        observeClimate()
    }

    private fun setupChart() {
        binding.chartTemperature.apply {
            description.isEnabled = false
            setTouchEnabled(true)
            isDragEnabled = true
            setScaleEnabled(true)
            legend.isEnabled = true
            xAxis.labelRotationAngle = 0f
            axisRight.isEnabled = false
            axisLeft.apply {
                axisMinimum = -5f
                axisMaximum = 50f
            }
        }
    }

    private fun setupControls() {
        // Ventilateur ON/OFF
        binding.switchFan.setOnCheckedChangeListener { _, checked ->
            viewModel.setFan(checked)
        }

        // Vitesse ventilateur
        binding.radioGroupFanSpeed.setOnCheckedChangeListener { _, checkedId ->
            val speed = when (checkedId) {
                binding.radioFanLow.id    -> FanSpeed.LOW
                binding.radioFanMedium.id -> FanSpeed.MEDIUM
                binding.radioFanHigh.id   -> FanSpeed.HIGH
                else -> FanSpeed.LOW
            }
            viewModel.setFanSpeed(speed)
        }

        // Mode automatique
        binding.switchFanAuto.setOnCheckedChangeListener { _, checked ->
            viewModel.setFanAutoMode(checked)
            // Désactiver contrôle manuel en mode auto
            binding.switchFan.isEnabled   = !checked
            binding.radioGroupFanSpeed.isEnabled = !checked
        }
    }

    private fun observeClimate() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewModel.homeState.collectLatest { state ->
                val climate = state.climate

                // Mise à jour affichage
                binding.tvTemperatureValue.text = "%.1f°C".format(climate.temperature)
                binding.tvHumidityValue.text    = "%.0f%%".format(climate.humidity)
                binding.tvFanSpeedValue.text    = climate.fanSpeed.name

                // Alerte couleur température
                val alertColor = when (climate.alertType) {
                    ClimateAlert.HIGH_TEMP -> Color.RED
                    ClimateAlert.LOW_TEMP  -> Color.BLUE
                    ClimateAlert.NORMAL    -> Color.parseColor("#4CAF50")
                }
                binding.tvTemperatureValue.setTextColor(alertColor)
                binding.cardTempAlert.visibility = if (climate.alertType != ClimateAlert.NORMAL)
                    View.VISIBLE else View.GONE
                binding.tvAlertMessage.text = when (climate.alertType) {
                    ClimateAlert.HIGH_TEMP -> "⚠️ Température trop élevée (>35°C)"
                    ClimateAlert.LOW_TEMP  -> "⚠️ Température trop basse (<10°C)"
                    ClimateAlert.NORMAL    -> ""
                }

                // Synchroniser switches
                binding.switchFan.isChecked     = climate.isFanOn
                binding.switchFanAuto.isChecked = climate.isAutoMode
                when (climate.fanSpeed) {
                    FanSpeed.LOW    -> binding.radioFanLow.isChecked    = true
                    FanSpeed.MEDIUM -> binding.radioFanMedium.isChecked = true
                    FanSpeed.HIGH   -> binding.radioFanHigh.isChecked   = true
                }

                // Mettre à jour le graphique
                updateChart(climate.temperature)
            }
        }
    }

    private fun updateChart(temperature: Float) {
        if (tempHistory.size >= 20) tempHistory.removeAt(0)
        tempHistory.add(Entry(pointCount++, temperature))

        val dataSet = LineDataSet(tempHistory, "Température (°C)").apply {
            color = Color.RED
            valueTextColor = Color.BLACK
            lineWidth = 2f
            setCircleColor(Color.RED)
            setDrawFilled(true)
            fillColor = Color.parseColor("#33FF5252")
        }
        binding.chartTemperature.data = LineData(dataSet)
        binding.chartTemperature.invalidate()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}

