/*
 * Copyright (C) 2024 Paranoid Android
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package co.aospa.dolby.amazon.geq.data

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import co.aospa.dolby.amazon.DolbyConstants.Companion.PREF_PRESET
import co.aospa.dolby.amazon.DolbyConstants.Companion.dlog
import co.aospa.dolby.amazon.DolbyController
import co.aospa.dolby.amazon.R

class EqualizerRepository(private val context: Context) {

    private val dolbyController by lazy { DolbyController.getInstance(context) }

    // Preset is saved as a string of comma separated gains in SharedPreferences
    // and is unique to each profile ID
    private val profile = dolbyController.profile
    private val profileSharedPrefs by lazy {
        context.getSharedPreferences("profile_$profile", Context.MODE_PRIVATE)
    }
    private val presetsSharedPrefs by lazy {
        context.getSharedPreferences("presets", Context.MODE_PRIVATE)
    }

    val builtInPresets: List<Preset> by lazy {
        val names = context.resources.getStringArray(R.array.dolby_preset_entries)
        val presets = context.resources.getStringArray(R.array.dolby_preset_values)
        List(names.size) { index ->
            Preset(name = names[index], bandGains = deserializeGains(presets[index]))
        }
    }

    val defaultPreset by lazy { builtInPresets[0] } // Flat

    // User defined presets are stored in a SharedPreferences as
    // key - preset name
    // value - comma separated string of gains
    val userPresets: List<Preset>
        get() =
            presetsSharedPrefs.all.map { (key, value) ->
                Preset(
                    name = key,
                    bandGains = deserializeGains(value.toString()),
                    isUserDefined = true
                )
            }

    private var userPresetsListener: SharedPreferences.OnSharedPreferenceChangeListener? = null

    fun setOnUserPresetsChangedListener(listener: ((List<Preset>) -> Unit)?) {
        userPresetsListener?.let { presetsSharedPrefs.unregisterOnSharedPreferenceChangeListener(it) }
        userPresetsListener =
            listener?.let {
                SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
                    dlog(TAG, "presetsSharedPrefs changed")
                    it(userPresets)
                }
            }
        userPresetsListener?.let { presetsSharedPrefs.registerOnSharedPreferenceChangeListener(it) }
    }

    fun getBandGains(): List<BandGain> {
        val gains = profileSharedPrefs.getString(PREF_PRESET, dolbyController.getPreset())
        return if (gains.isNullOrEmpty()) {
                defaultPreset.bandGains
            } else {
                deserializeGains(gains)
            }
            .also { dlog(TAG, "getBandGains: $it") }
    }

    fun setBandGains(bandGains: List<BandGain>) {
        dlog(TAG, "setBandGains($bandGains)")
        val gains = serializeGains(bandGains)
        dolbyController.setPreset(gains)
        profileSharedPrefs.edit().putString(PREF_PRESET, gains).apply()
    }

    fun addPreset(preset: Preset) {
        dlog(TAG, "addPreset($preset)")
        presetsSharedPrefs.edit().putString(preset.name, serializeGains(preset.bandGains)).apply()
    }

    fun removePreset(preset: Preset) {
        dlog(TAG, "removePreset($preset)")
        presetsSharedPrefs.edit().remove(preset.name).apply()
    }

    private companion object {
        const val TAG = "EqRepository"

        val tenBandFreqs = intArrayOf(32, 64, 125, 250, 500, 1000, 2000, 4000, 8000, 16000)

        fun deserializeGains(bandGains: String): List<BandGain> {
            val gains: List<Int> =
                bandGains
                    .split(",")
                    .runCatching {
                        require(size == 20) { "Preset must have 20 elements, has only $size!" }
                        map { it.toInt() }.twentyToTenBandGains()
                    }
                    .onFailure { exception -> Log.e(TAG, "Failed to parse preset", exception) }
                    .getOrDefault(
                        // fallback to flat
                        List<Int>(10) { 0 }
                    )
            return List(10) { index -> BandGain(band = tenBandFreqs[index], gain = gains[index]) }
        }

        fun serializeGains(bandGains: List<BandGain>): String {
            return bandGains.map { it.gain }.tenToTwentyBandGains().joinToString(",")
        }

        // we show only 10 bands in UI however backend requires 20 bands
        fun List<Int>.tenToTwentyBandGains() =
            List<Int>(20) { index ->
                if (index % 2 == 1 && index < 19) {
                    // every odd element is the average of its surrounding elements
                    (this[(index - 1) / 2] + this[(index + 1) / 2]) / 2
                } else {
                    this[index / 2]
                }
            }

        fun List<Int>.twentyToTenBandGains() =
            // skip every odd element
            filterIndexed { index, _ -> index % 2 == 0 }
    }
}
