/*
 * Copyright (C) 2023-24 Paranoid Android
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package co.aospa.dolby.amazon.preference

import android.media.AudioAttributes
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.Toast
import androidx.preference.ListPreference
import androidx.preference.Preference
import androidx.preference.Preference.OnPreferenceChangeListener
import androidx.preference.PreferenceCategory
import androidx.preference.PreferenceFragmentCompat
import androidx.preference.SwitchPreference
import co.aospa.dolby.amazon.DolbyActivity
import co.aospa.dolby.amazon.DolbyConstants.Companion.PREF_BASS
import co.aospa.dolby.amazon.DolbyConstants.Companion.PREF_DIALOGUE
import co.aospa.dolby.amazon.DolbyConstants.Companion.PREF_HP_VIRTUALIZER
import co.aospa.dolby.amazon.DolbyConstants.Companion.PREF_IEQ
import co.aospa.dolby.amazon.DolbyConstants.Companion.PREF_PRESET
import co.aospa.dolby.amazon.DolbyConstants.Companion.PREF_PROFILE
import co.aospa.dolby.amazon.DolbyConstants.Companion.PREF_RESET
import co.aospa.dolby.amazon.DolbyConstants.Companion.PREF_SPK_VIRTUALIZER
import co.aospa.dolby.amazon.DolbyConstants.Companion.PREF_STEREO
import co.aospa.dolby.amazon.DolbyConstants.Companion.PREF_VOLUME
import co.aospa.dolby.amazon.DolbyConstants.Companion.dlog
import co.aospa.dolby.amazon.DolbyController
import co.aospa.dolby.amazon.R
import com.android.settingslib.widget.RadioButtonPreference

class DolbySettingsFragment : PreferenceFragmentCompat(), OnPreferenceChangeListener {

    private val switchBar by lazy { (requireActivity() as DolbyActivity).switchBar }
    private val profileCategory by lazy {
        findPreference<PreferenceCategory>("dolby_category_profile")!!
    }
    private val presetPref by lazy { findPreference<Preference>(PREF_PRESET)!! }
    private val ieqPref by lazy { findPreference<DolbyIeqPreference>(PREF_IEQ)!! }
    private val dialoguePref by lazy { findPreference<ListPreference>(PREF_DIALOGUE)!! }
    private val bassPref by lazy { findPreference<SwitchPreference>(PREF_BASS)!! }
    private val hpVirtPref by lazy { findPreference<SwitchPreference>(PREF_HP_VIRTUALIZER)!! }
    private val spkVirtPref by lazy {
        findPreference<SwitchPreference>(PREF_SPK_VIRTUALIZER)!!
    }
    private val volumePref by lazy { findPreference<SwitchPreference>(PREF_VOLUME)!! }
    private val resetPref by lazy { findPreference<Preference>(PREF_RESET)!! }
    private val settingsCategory by lazy {
        findPreference<PreferenceCategory>("dolby_category_settings")!!
    }
    private var stereoPref: ListPreference? = null
    private val profilePrefs = mutableListOf<RadioButtonPreference>()

    private val dolbyController by lazy { DolbyController.getInstance(requireContext()) }
    private val audioManager by lazy { requireContext().getSystemService(AudioManager::class.java) }
    private val handler = Handler(Looper.getMainLooper())

    private var isOnSpeaker = true
        set(value) {
            if (field == value) return
            field = value
            dlog(TAG, "setIsOnSpeaker($value)")
            updateProfileSpecificPrefs()
        }

    private val audioDeviceCallback =
        object : AudioDeviceCallback() {
            override fun onAudioDevicesAdded(addedDevices: Array<AudioDeviceInfo>) {
                dlog(TAG, "onAudioDevicesAdded")
                updateSpeakerState()
            }

            override fun onAudioDevicesRemoved(removedDevices: Array<AudioDeviceInfo>) {
                dlog(TAG, "onAudioDevicesRemoved")
                updateSpeakerState()
            }
        }

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        dlog(TAG, "onCreatePreferences")
        setPreferencesFromResource(R.xml.dolby_settings, rootKey)

        stereoPref = findPreference<ListPreference>(PREF_STEREO)!!
        if (!requireContext().getResources().getBoolean(R.bool.dolby_stereo_widening_supported)) {
            settingsCategory.removePreference(stereoPref!!)
            stereoPref = null
        }

        val profile = dolbyController.profile
        preferenceManager.preferenceDataStore =
            DolbyPreferenceStore(requireContext()).also { it.profile = profile }

        val entries = resources.getStringArray(R.array.dolby_profile_entries)
        val values = resources.getStringArray(R.array.dolby_profile_values)
        val summaries = resources.getStringArray(R.array.dolby_profile_summaries)
        entries.forEachIndexed { index, entry ->
            val pref =
                RadioButtonPreference(requireContext()).apply {
                    key = "${PREF_PROFILE}_${values[index]}"
                    title = entry
                    summary = summaries[index]
                    isPersistent = false
                    setOnClickListener { onProfileSelected(values[index].toInt()) }
                }
            profileCategory.addPreference(pref)
            profilePrefs.add(pref)
        }

        hpVirtPref.onPreferenceChangeListener = this
        spkVirtPref.onPreferenceChangeListener = this
        stereoPref?.onPreferenceChangeListener = this
        dialoguePref.onPreferenceChangeListener = this
        bassPref.onPreferenceChangeListener = this
        volumePref.onPreferenceChangeListener = this
        ieqPref.onPreferenceChangeListener = this

        resetPref.setOnPreferenceClickListener {
            dolbyController.resetProfileSpecificSettings()
            updateProfileSpecificPrefs()
            Toast.makeText(
                    requireContext(),
                    getString(R.string.dolby_reset_profile_toast, dolbyController.getProfileName()),
                    Toast.LENGTH_SHORT
                )
                .show()
            true
        }

        audioManager!!.registerAudioDeviceCallback(audioDeviceCallback, handler)
        updateSpeakerState()
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        switchBar.isChecked = dolbyController.dsOn
        switchBar.onSwitchChanged = { isChecked ->
            dlog(TAG, "switchBar -> $isChecked")
            dolbyController.setDsOnAndPersist(isChecked)
            updateProfileSpecificPrefs()
        }
        updateProfileSpecificPrefs()
    }

    override fun onDestroyView() {
        dlog(TAG, "onDestroyView")
        switchBar.onSwitchChanged = null
        audioManager!!.unregisterAudioDeviceCallback(audioDeviceCallback)
        super.onDestroyView()
    }

    override fun onResume() {
        super.onResume()
        switchBar.isChecked = dolbyController.dsOn
        updateProfileSpecificPrefs()
    }

    private fun onProfileSelected(profile: Int) {
        dlog(TAG, "onProfileSelected: $profile")
        dolbyController.profile = profile
        val store = preferenceManager.preferenceDataStore as DolbyPreferenceStore
        store.putString(PREF_PROFILE, profile.toString())
        store.profile = profile
        updateProfileSpecificPrefs()
    }

    override fun onPreferenceChange(preference: Preference, newValue: Any): Boolean {
        dlog(TAG, "onPreferenceChange: key=${preference.key} value=$newValue")
        when (preference.key) {
            PREF_SPK_VIRTUALIZER -> {
                dolbyController.setSpeakerVirtEnabled(newValue as Boolean)
            }

            PREF_HP_VIRTUALIZER -> {
                dolbyController.setHeadphoneVirtEnabled(newValue as Boolean)
            }

            PREF_STEREO -> {
                dolbyController.setStereoWideningAmount(newValue.toString().toInt())
            }

            PREF_DIALOGUE -> {
                dolbyController.setDialogueEnhancerAmount(newValue.toString().toInt())
            }

            PREF_BASS -> {
                dolbyController.setBassEnhancerEnabled(newValue as Boolean)
            }

            PREF_VOLUME -> {
                dolbyController.setVolumeLevelerEnabled(newValue as Boolean)
            }

            PREF_IEQ -> {
                dolbyController.setIeqPreset(newValue.toString().toInt())
            }

            else -> return false
        }
        return true
    }

    private fun updateSpeakerState() {
        val device = audioManager!!.getDevicesForAttributes(ATTRIBUTES_MEDIA)[0]
        isOnSpeaker = (device.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER)
    }

    private fun updateProfileSpecificPrefs() {
        val unknownRes = getString(R.string.dolby_unknown)
        val headphoneRes = getString(R.string.dolby_connect_headphones)
        val dsOn = dolbyController.dsOn
        val currentProfile = dolbyController.profile

        dlog(
            TAG,
            "updateProfileSpecificPrefs: dsOn=$dsOn currentProfile=$currentProfile" +
                " isOnSpeaker=$isOnSpeaker"
        )

        profileCategory.isEnabled = dsOn
        profilePrefs.forEach { it.isChecked = it.key == "${PREF_PROFILE}_$currentProfile" }

        val enable = dsOn && (currentProfile != -1)
        settingsCategory.isEnabled = enable
        hpVirtPref.isEnabled = !isOnSpeaker
        stereoPref?.isEnabled = !isOnSpeaker

        if (!enable) return

        presetPref.summary = dolbyController.getPresetName()

        val ieqValue = dolbyController.getIeqPreset(currentProfile)
        ieqPref.apply {
            if (entryValues.contains(ieqValue.toString())) {
                summary = "%s"
                value = ieqValue.toString()
            } else {
                summary = unknownRes
                dlog(TAG, "ieq value $ieqValue unknown")
            }
        }

        val deValue = dolbyController.getDialogueEnhancerAmount(currentProfile).toString()
        dialoguePref.apply {
            if (entryValues.contains(deValue)) {
                summary = "%s"
                value = deValue
            } else {
                summary = unknownRes
                dlog(TAG, "dialogue enhancer value $deValue unknown")
            }
        }

        spkVirtPref.isChecked = dolbyController.getSpeakerVirtEnabled(currentProfile)
        volumePref.isChecked = dolbyController.getVolumeLevelerEnabled(currentProfile)
        bassPref.isChecked = dolbyController.getBassEnhancerEnabled(currentProfile)

        // below prefs are not enabled on loudspeaker
        if (isOnSpeaker) {
            stereoPref?.summary = headphoneRes
            hpVirtPref.summary = headphoneRes
            return
        }

        val swValue = dolbyController.getStereoWideningAmount(currentProfile).toString()
        stereoPref?.apply {
            if (entryValues.contains(swValue)) {
                summary = "%s"
                value = swValue
            } else {
                summary = unknownRes
                dlog(TAG, "stereo widening value $swValue unknown")
            }
        }

        hpVirtPref.apply {
            isChecked = dolbyController.getHeadphoneVirtEnabled(currentProfile)
            summary = null
        }
    }

    companion object {
        private const val TAG = "DolbySettingsFragment"
        private val ATTRIBUTES_MEDIA =
            AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).build()
    }
}
