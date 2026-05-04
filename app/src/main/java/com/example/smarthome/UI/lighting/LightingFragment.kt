package com.example.smarthome.UI.lighting
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.lifecycleScope
import com.google.android.material.card.MaterialCardView
import com.google.android.material.switchmaterial.SwitchMaterial
import com.example.smarthome.R
import com.example.smarthome.data.model.Light
import com.example.smarthome.data.model.Room
import com.example.smarthome.databinding.FragmentLightingBinding
import com.example.smarthome.viewmodel.HomeViewModel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
class LightingFragment : Fragment() {
    private var _binding: FragmentLightingBinding? = null
    private val binding get() = _binding!!
    private val viewModel: HomeViewModel by activityViewModels()

    // Garde une référence aux switches pour éviter les boucles de listener
    private val lightSwitches = mutableMapOf<String, SwitchMaterial>()
    private val roomSwitches  = mutableMapOf<String, SwitchMaterial>()

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentLightingBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // ── Bouton "Tout allumer" ──────────────────────────────────────────
        binding.btnAllOn.setOnClickListener  { viewModel.toggleAllLights(true) }
        binding.btnAllOff.setOnClickListener { viewModel.toggleAllLights(false) }

        observeState()
    }

    private fun observeState() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewModel.homeState.collectLatest { state ->
                buildRoomCards(state.rooms)
            }
        }
    }

    /**
     * Construit dynamiquement une card par pièce avec :
     *  - Un switch "Toute la pièce"
     *  - Un switch par lumière individuelle
     */
    private fun buildRoomCards(rooms: List<Room>) {
        val container = binding.roomCardsContainer

        rooms.forEach { room ->
            // Chercher si la card existe déjà (pour éviter de recréer à chaque update)
            val existingCard = container.findViewWithTag<MaterialCardView>("card_${room.id}")

            if (existingCard == null) {
                // Créer la card pour cette pièce
                val card = createRoomCard(room)
                container.addView(card)
            } else {
                // Mettre à jour les switches existants sans recréer les vues
                updateRoomSwitches(room)
            }
        }
    }

    private fun createRoomCard(room: Room): MaterialCardView {
        val ctx = requireContext()

        val card = MaterialCardView(ctx).apply {
            tag = "card_${room.id}"
            radius = 16f.dpToPx()
            cardElevation = 4f.dpToPx()
            setContentPadding(16.dpToPx().toInt(), 16.dpToPx().toInt(),
                16.dpToPx().toInt(), 16.dpToPx().toInt())
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 0, 0, 12.dpToPx().toInt()) }
        }

        val layout = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
        }

        // ── En-tête pièce (titre + switch global) ─────────────────────────
        val header = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER_VERTICAL
        }

        val titleView = android.widget.TextView(ctx).apply {
            text = room.name
            textSize = 17f
            setTypeface(null, android.graphics.Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        val roomSwitch = SwitchMaterial(ctx).apply {
            tag = "room_switch_${room.id}"
            isChecked = room.lights.all { it.isOn }
        }
        roomSwitches[room.id] = roomSwitch

        roomSwitch.setOnCheckedChangeListener { _, checked ->
            viewModel.toggleRoomLights(room.id, checked)
        }

        header.addView(titleView)
        header.addView(roomSwitch)
        layout.addView(header)

        // ── Séparateur ────────────────────────────────────────────────────
        val divider = View(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 1
            ).apply { setMargins(0, 8.dpToPx().toInt(), 0, 8.dpToPx().toInt()) }
            setBackgroundColor(ctx.getColor(R.color.colorPrimaryContainer))
        }
        layout.addView(divider)

        // ── Switch par lumière individuelle ───────────────────────────────
        room.lights.forEach { light ->
            val lightRow = createLightRow(light)
            layout.addView(lightRow)
        }

        card.addView(layout)
        return card
    }

    private fun createLightRow(light: Light): LinearLayout {
        val ctx = requireContext()

        val row = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 4.dpToPx().toInt(), 0, 4.dpToPx().toInt()) }
        }

        // Icône lumière
        val icon = android.widget.ImageView(ctx).apply {
            setImageResource(if (light.isOn) R.drawable.ic_light_on else R.drawable.ic_light_off)
            tag = "icon_${light.id}"
            layoutParams = LinearLayout.LayoutParams(24.dpToPx().toInt(), 24.dpToPx().toInt())
                .apply { setMargins(0, 0, 12.dpToPx().toInt(), 0) }
        }

        // Nom de la lumière
        val nameView = android.widget.TextView(ctx).apply {
            text = light.name
            textSize = 14f
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        // Switch individuel
        val lightSwitch = SwitchMaterial(ctx).apply {
            tag = "light_switch_${light.id}"
            isChecked = light.isOn
        }
        lightSwitches[light.id] = lightSwitch

        lightSwitch.setOnCheckedChangeListener { _, checked ->
            (row.findViewWithTag<android.widget.ImageView>("icon_${light.id}"))
                ?.setImageResource(if (checked) R.drawable.ic_light_on else R.drawable.ic_light_off)
            viewModel.toggleLight(light.room, light.id, checked)
        }

        row.addView(icon)
        row.addView(nameView)
        row.addView(lightSwitch)
        return row
    }

    private fun updateRoomSwitches(room: Room) {
        // Mettre à jour le switch de la pièce
        roomSwitches[room.id]?.let { sw ->
            sw.setOnCheckedChangeListener(null)
            sw.isChecked = room.lights.all { it.isOn }
            sw.setOnCheckedChangeListener { _, checked ->
                viewModel.toggleRoomLights(room.id, checked)
            }
        }
        // Mettre à jour chaque switch de lumière
        room.lights.forEach { light ->
            lightSwitches[light.id]?.let { sw ->
                sw.setOnCheckedChangeListener(null)
                sw.isChecked = light.isOn
                sw.setOnCheckedChangeListener { _, checked ->
                    viewModel.toggleLight(light.room, light.id, checked)
                }
            }
        }
    }

    private fun Float.dpToPx() = this * resources.displayMetrics.density
    private fun Int.dpToPx()   = this * resources.displayMetrics.density

    override fun onDestroyView() {
        lightSwitches.clear()
        roomSwitches.clear()
        super.onDestroyView()
        _binding = null
    }
}