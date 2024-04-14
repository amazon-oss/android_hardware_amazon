/*
 * Copyright (C) 2024 Paranoid Android
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package co.aospa.dolby.amazon.geq

import android.app.Activity
import android.app.AlertDialog
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import co.aospa.dolby.amazon.R
import co.aospa.dolby.amazon.geq.data.EqualizerRepository
import co.aospa.dolby.amazon.geq.ui.EqualizerViewModel
import co.aospa.dolby.amazon.geq.ui.VerticalSeekBar

class EqualizerActivity : Activity() {

    private lateinit var viewModel: EqualizerViewModel
    private lateinit var presetSpinner: Spinner
    private lateinit var presetAdapter: ArrayAdapter<String>
    private val sliders = mutableListOf<VerticalSeekBar>()
    private val gainLabels = mutableListOf<TextView>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        actionBar?.setDisplayHomeAsUpEnabled(true)
        setContentView(R.layout.activity_equalizer)
        viewModel = EqualizerViewModel(EqualizerRepository(applicationContext))

        presetSpinner = findViewById(R.id.preset_spinner)
        presetAdapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, mutableListOf())
        presetAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        presetSpinner.adapter = presetAdapter
        presetSpinner.onItemSelectedListener =
            object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(p: AdapterView<*>?, v: View?, pos: Int, id: Long) {
                    val preset = viewModel.presets.getOrNull(pos) ?: return
                    if (preset.name != viewModel.preset.name) viewModel.setPreset(preset)
                }

                override fun onNothingSelected(p: AdapterView<*>?) {}
            }

        findViewById<ImageButton>(R.id.preset_new).setOnClickListener {
            showPresetNameDialog(R.string.dolby_geq_new_preset, "") {
                viewModel.createNewPreset(it)
            }
        }
        findViewById<ImageButton>(R.id.preset_rename).setOnClickListener {
            val preset = viewModel.preset
            showPresetNameDialog(R.string.dolby_geq_rename_preset, preset.name) {
                viewModel.renamePreset(preset, it)
            }
        }
        findViewById<ImageButton>(R.id.preset_delete).setOnClickListener {
            showConfirmation(R.string.dolby_geq_delete_preset_prompt) {
                viewModel.deletePreset(viewModel.preset)
            }
        }
        findViewById<ImageButton>(R.id.preset_reset).setOnClickListener {
            if (viewModel.preset.isUserDefined) {
                showConfirmation(R.string.dolby_geq_reset_gains_prompt) { viewModel.reset() }
            } else {
                viewModel.reset()
            }
        }

        buildBands(findViewById(R.id.bands))
        viewModel.onChanged = { updateViews() }
        updateViews()
    }

    override fun onDestroy() {
        viewModel.release()
        super.onDestroy()
    }

    override fun onNavigateUp(): Boolean {
        finish()
        return true
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    private fun label(text: String, gravity: Int = Gravity.CENTER) =
        TextView(this).apply {
            this.text = text
            this.gravity = gravity
            setTextAppearance(android.R.style.TextAppearance_DeviceDefault_Small)
        }

    // Gain range is of -100->100 in backend, but actually is -10->10 dB.
    private fun buildBands(container: LinearLayout) {
        val sliderHeight = dp(200)
        container.addView(
            LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPaddingRelative(0, 0, dp(8), 0)
                addView(label(getString(R.string.dolby_geq_slider_label_gain), Gravity.END))
                addView(
                    FrameLayout(this@EqualizerActivity).apply {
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
                VerticalSeekBar(this).apply {
                    max = 200
                    onValueChangeFinished = { viewModel.setGain(index, it - 100) }
                    setOnSeekBarChangeListener(
                        object : android.widget.SeekBar.OnSeekBarChangeListener {
                            override fun onProgressChanged(
                                s: android.widget.SeekBar?,
                                progress: Int,
                                fromUser: Boolean
                            ) {
                                gain.text = formatGain(progress - 100)
                            }

                            override fun onStartTrackingTouch(s: android.widget.SeekBar?) {}

                            override fun onStopTrackingTouch(s: android.widget.SeekBar?) {}
                        }
                    )
                }
            val band = bandGain.band
            container.addView(
                LinearLayout(this).apply {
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
        val userDefined = current.isUserDefined
        findViewById<View>(R.id.preset_rename).visibility = if (userDefined) View.VISIBLE else View.GONE
        findViewById<View>(R.id.preset_delete).visibility = if (userDefined) View.VISIBLE else View.GONE
        current.bandGains.forEachIndexed { index, bandGain ->
            sliders[index].progress = bandGain.gain + 100
            gainLabels[index].text = formatGain(bandGain.gain)
        }
    }

    private fun showPresetNameDialog(
        title: Int,
        name: String,
        onPresetNameSet: (String) -> co.aospa.dolby.amazon.geq.ui.PresetNameValidationError?
    ) {
        val input =
            EditText(this).apply {
                setText(name)
                setSingleLine()
                hint = getString(R.string.dolby_geq_preset_name)
            }
        val container =
            FrameLayout(this).apply {
                setPaddingRelative(dp(24), dp(8), dp(24), 0)
                addView(input)
            }
        val dialog =
            AlertDialog.Builder(this)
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
                    input.error = error.toErrorMessage(this)
                }
            }
        }
        dialog.show()
    }

    private fun showConfirmation(text: Int, onConfirm: () -> Unit) {
        AlertDialog.Builder(this)
            .setMessage(text)
            .setPositiveButton(android.R.string.ok) { _, _ -> onConfirm() }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }
}
