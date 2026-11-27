/*
 * Copyright (C) 2024 Paranoid Android
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package co.aospa.dolby.amazon.geq.ui

import android.app.AlertDialog
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.AdapterView
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import androidx.preference.PreferenceFragmentCompat
import co.aospa.dolby.amazon.R
import co.aospa.dolby.amazon.geq.data.EqualizerRepository
import com.android.settingslib.widget.ActionButtonsPreference
import com.android.settingslib.widget.LayoutPreference
import com.android.settingslib.widget.settingsspinner.SettingsSpinner
import com.android.settingslib.widget.settingsspinner.SettingsSpinnerAdapter

class EqualizerFragment : PreferenceFragmentCompat() {

    private lateinit var viewModel: EqualizerViewModel
    private lateinit var presetSpinner: SettingsSpinner
    private lateinit var presetAdapter: SettingsSpinnerAdapter<String>
    private lateinit var actionButtons: ActionButtonsPreference
    private val sliders = mutableListOf<VerticalSeekBar>()
    private val gainLabels = mutableListOf<TextView>()

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        val context = requireContext()
        viewModel = EqualizerViewModel(EqualizerRepository(context.applicationContext))
        preferenceScreen = preferenceManager.createPreferenceScreen(context)

        val presetPref = LayoutPreference(context, R.layout.eq_preset).apply { isSelectable = false }
        presetSpinner = presetPref.findViewById(R.id.preset_spinner)
        presetAdapter = SettingsSpinnerAdapter(context)
        presetSpinner.adapter = presetAdapter
        presetSpinner.onItemSelectedListener =
            object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(p: AdapterView<*>?, v: View?, pos: Int, id: Long) {
                    val preset = viewModel.presets.getOrNull(pos) ?: return
                    if (preset.name != viewModel.preset.name) viewModel.setPreset(preset)
                }

                override fun onNothingSelected(p: AdapterView<*>?) {}
            }

        val bandsPref = LayoutPreference(context, R.layout.eq_bands).apply { isSelectable = false }
        buildBands(bandsPref.findViewById(R.id.bands))

        actionButtons =
            ActionButtonsPreference(context)
                .setButton1Text(R.string.dolby_geq_new_preset)
                .setButton1Icon(R.drawable.save_as_24px)
                .setButton1OnClickListener {
                    showPresetNameDialog(R.string.dolby_geq_new_preset, "") {
                        viewModel.createNewPreset(it)
                    }
                }
                .setButton2Text(R.string.dolby_geq_rename_preset)
                .setButton2Icon(R.drawable.ic_edit)
                .setButton2OnClickListener {
                    val preset = viewModel.preset
                    showPresetNameDialog(R.string.dolby_geq_rename_preset, preset.name) {
                        viewModel.renamePreset(preset, it)
                    }
                }
                .setButton3Text(R.string.dolby_geq_delete_preset)
                .setButton3Icon(R.drawable.ic_delete)
                .setButton3OnClickListener {
                    showConfirmation(R.string.dolby_geq_delete_preset_prompt) {
                        viewModel.deletePreset(viewModel.preset)
                    }
                }
                .setButton4Text(R.string.dolby_geq_reset_gains)
                .setButton4Icon(R.drawable.reset_settings_24px)
                .setButton4OnClickListener {
                    if (viewModel.preset.isUserDefined) {
                        showConfirmation(R.string.dolby_geq_reset_gains_prompt) { viewModel.reset() }
                    } else {
                        viewModel.reset()
                    }
                }

        preferenceScreen.addPreference(presetPref)
        preferenceScreen.addPreference(bandsPref)
        preferenceScreen.addPreference(actionButtons)

        viewModel.onChanged = { updateViews() }
        updateViews()
    }

    override fun onDestroy() {
        viewModel.release()
        super.onDestroy()
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    private fun label(text: String, gravity: Int = Gravity.CENTER) =
        TextView(requireContext()).apply {
            this.text = text
            this.gravity = gravity
            setTextAppearance(android.R.style.TextAppearance_DeviceDefault_Small)
        }

    // Gain range is of -100->100 in backend, but actually is -10->10 dB.
    private fun buildBands(container: LinearLayout) {
        val context = requireContext()
        val sliderHeight = dp(240)
        container.addView(
            LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                setPaddingRelative(0, 0, dp(8), 0)
                addView(label(getString(R.string.dolby_geq_slider_label_gain), Gravity.END))
                addView(
                    FrameLayout(context).apply {
                        addView(label("+10 dB", Gravity.END), frame(Gravity.TOP or Gravity.END))
                        addView(label("0 dB", Gravity.END), frame(Gravity.CENTER_VERTICAL or Gravity.END))
                        addView(label("-10 dB", Gravity.END), frame(Gravity.BOTTOM or Gravity.END))
                    },
                    LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, sliderHeight)
                )
                addView(label("Hz", Gravity.END))
            }
        )
        viewModel.preset.bandGains.forEachIndexed { index, bandGain ->
            val gain = label("")
            val slider =
                VerticalSeekBar(context).apply {
                    max = 200
                    onValueChangeFinished = { viewModel.setGain(index, it - 100) }
                    setOnSeekBarChangeListener(
                        object : SeekBar.OnSeekBarChangeListener {
                            override fun onProgressChanged(s: SeekBar?, progress: Int, user: Boolean) {
                                gain.text = formatGain(progress - 100)
                            }

                            override fun onStartTrackingTouch(s: SeekBar?) {}

                            override fun onStopTrackingTouch(s: SeekBar?) {}
                        }
                    )
                }
            val band = bandGain.band
            container.addView(
                LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER_HORIZONTAL
                    addView(gain)
                    addView(slider, LinearLayout.LayoutParams(dp(40), sliderHeight))
                    addView(label(if (band >= 1000) "${band / 1000}k" else "$band"))
                },
                LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            )
            sliders.add(slider)
            gainLabels.add(gain)
        }
    }

    private fun frame(gravity: Int) =
        FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT,
            FrameLayout.LayoutParams.WRAP_CONTENT,
            gravity
        )

    private fun formatGain(gain: Int) = "%.1f".format(gain / 10f)

    private fun updateViews() {
        val presets = viewModel.presets
        val current = viewModel.preset
        val names = presets.map { it.name }.toMutableList()
        var selected = names.indexOf(current.name)
        if (selected == -1) {
            names.add(current.name)
            selected = names.size - 1
        }
        presetAdapter.clear()
        presetAdapter.addAll(names)
        presetSpinner.setSelection(selected, false)
        actionButtons
            .setButton2Visible(current.isUserDefined)
            .setButton3Visible(current.isUserDefined)
        current.bandGains.forEachIndexed { index, bandGain ->
            sliders[index].progress = bandGain.gain + 100
            gainLabels[index].text = formatGain(bandGain.gain)
        }
    }

    private fun showPresetNameDialog(
        title: Int,
        name: String,
        onPresetNameSet: (String) -> PresetNameValidationError?
    ) {
        val context = requireContext()
        val input =
            EditText(context).apply {
                setText(name)
                setSingleLine()
                hint = getString(R.string.dolby_geq_preset_name)
            }
        val container =
            FrameLayout(context).apply {
                setPaddingRelative(dp(24), dp(8), dp(24), 0)
                addView(input)
            }
        val dialog =
            AlertDialog.Builder(context)
                .setTitle(title)
                .setView(container)
                .setPositiveButton(android.R.string.ok, null)
                .setNegativeButton(android.R.string.cancel, null)
                .create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val error = onPresetNameSet(input.text.toString())
                if (error == null) {
                    dialog.dismiss()
                } else {
                    input.error = error.toErrorMessage(context)
                }
            }
        }
        dialog.show()
    }

    private fun showConfirmation(text: Int, onConfirm: () -> Unit) {
        AlertDialog.Builder(requireContext())
            .setMessage(text)
            .setPositiveButton(android.R.string.ok) { _, _ -> onConfirm() }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }
}
