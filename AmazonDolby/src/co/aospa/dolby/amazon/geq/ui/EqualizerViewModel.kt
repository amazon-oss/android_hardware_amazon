/*
 * Copyright (C) 2024 Paranoid Android
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package co.aospa.dolby.amazon.geq.ui

import co.aospa.dolby.amazon.DolbyConstants.Companion.dlog
import co.aospa.dolby.amazon.geq.data.EqualizerRepository
import co.aospa.dolby.amazon.geq.data.Preset

const val TAG = "EqViewModel"

class EqualizerViewModel(private val repository: EqualizerRepository) {

    var presets: List<Preset> = repository.builtInPresets
        private set

    private var currentPreset: Preset = repository.defaultPreset

    val preset: Preset
        get() = currentPreset

    var onChanged: (() -> Unit)? = null

    init {
        updatePresets(repository.userPresets)
        // We can restore the active preset only after the presets list is populated,
        // since we do not save the preset name but only its gains.
        val bandGains = repository.getBandGains()
        currentPreset =
            presets.find { bandGains == it.bandGains }
                ?: Preset(name = "Custom", bandGains = bandGains)
        dlog(TAG, "restored preset: $currentPreset")
        repository.setOnUserPresetsChangedListener { updatePresets(it) }
    }

    // Update the list of presets: combined list of user defined presets if any,
    // and then the built in presets.
    private fun updatePresets(userPresets: List<Preset>) {
        dlog(TAG, "updated userPresets: $userPresets")
        presets = userPresets + repository.builtInPresets
        onChanged?.invoke()
    }

    // Update the preset in repository everytime we set it here
    private fun updatePreset(value: Preset) {
        currentPreset = value
        dlog(TAG, "updated preset: $value")
        repository.setBandGains(value.bandGains)
        if (value.isUserDefined) {
            repository.addPreset(value)
        }
        onChanged?.invoke()
    }

    fun release() {
        repository.setOnUserPresetsChangedListener(null)
        onChanged = null
    }

    fun reset() {
        dlog(TAG, "reset()")
        if (preset.isUserDefined) {
            // Reset gains to 0
            updatePreset(preset.copy(bandGains = repository.defaultPreset.bandGains))
        } else {
            // Switch to flat preset
            updatePreset(repository.defaultPreset)
        }
    }

    fun setPreset(preset: Preset) {
        dlog(TAG, "setPreset($preset)")
        updatePreset(preset)
    }

    fun setGain(index: Int, gain: Int) {
        dlog(TAG, "setGain($index, $gain)")
        updatePreset(
            preset.run {
                copy(
                    name = if (!isUserDefined) "Custom" else name,
                    bandGains =
                        bandGains
                            .toMutableList()
                            // create a new object to ensure the flow emits an update.
                            .apply { this[index] = this[index].copy(gain = gain) }
                            .toList(),
                    isMutated = true
                )
            }
        )
    }

    // Returns string containing the error message if it failed, otherwise null
    private fun validatePresetName(name: String): PresetNameValidationError? {
        // Ensure we don't have another preset with the same name
        return if (presets.any { it.name.equals(name.trim(), ignoreCase = true) }) {
            PresetNameValidationError.NAME_EXISTS
        } else if (name.length > 50) {
            PresetNameValidationError.NAME_TOO_LONG
        } else null
    }

    fun createNewPreset(name: String): PresetNameValidationError? {
        dlog(TAG, "createNewPreset($name)")
        validatePresetName(name)?.let {
            dlog(TAG, "createNewPreset failed: $it")
            return it
        }
        updatePreset(preset.copy(name = name.trim(), isUserDefined = true, isMutated = false))
        return null
    }

    fun renamePreset(preset: Preset, name: String): PresetNameValidationError? {
        dlog(TAG, "renamePreset($preset, $name)")
        // create a preset with the new name and same gains
        createNewPreset(name = name)?.let {
            dlog(TAG, "renamePreset failed")
            return it
        }
        // and delete the old one.
        deletePreset(preset, shouldReset = false)
        return null
    }

    fun deletePreset(preset: Preset, shouldReset: Boolean = true) {
        dlog(TAG, "deletePreset($preset)")
        repository.removePreset(preset)
        if (shouldReset) {
            updatePreset(repository.defaultPreset)
        }
    }
}
