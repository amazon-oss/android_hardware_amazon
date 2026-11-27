/*
 * Copyright (C) 2023-24 Paranoid Android
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package co.aospa.dolby.amazon

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import com.android.settingslib.drawer.DynamicSummary
import com.android.settingslib.drawer.MasterSwitchController
import com.android.settingslib.drawer.SwitchController
import com.android.settingslib.drawer.SwitchesProvider

class DolbySwitchesProvider : SwitchesProvider() {

    override fun createSwitchControllers(): List<SwitchController> =
        listOf(DolbySwitchController(context!!))

    private class DolbySwitchController(private val context: Context) :
        MasterSwitchController(), DynamicSummary {

        private val dolbyController by lazy { DolbyController.getInstance(context) }

        override fun getSwitchKey() = SWITCH_KEY

        override fun isChecked() = dolbyController.dsOn

        override fun onCheckedChanged(checked: Boolean): Boolean {
            dolbyController.setDsOnAndPersist(checked)
            return true
        }

        override fun getErrorMessage(attemptedChecked: Boolean): String? = null

        override fun getDynamicSummary(): String {
            if (!dolbyController.dsOn) {
                return context.getString(R.string.dolby_off)
            }
            return dolbyController.getProfileName()?.let {
                context.getString(R.string.dolby_on_with_profile, it)
            } ?: context.getString(R.string.dolby_on)
        }
    }

    companion object {
        private const val AUTHORITY = "co.aospa.dolby.amazon.switches"
        private const val SWITCH_KEY = "dolby"

        private val NOTIFY_METHODS =
            listOf(SwitchesProvider.METHOD_IS_CHECKED, SwitchesProvider.METHOD_GET_DYNAMIC_SUMMARY)

        fun notifyChanged(context: Context) {
            NOTIFY_METHODS.forEach { method ->
                val uri =
                    Uri.Builder()
                        .scheme(ContentResolver.SCHEME_CONTENT)
                        .authority(AUTHORITY)
                        .appendPath(method)
                        .appendPath(SWITCH_KEY)
                        .build()
                context.contentResolver.notifyChange(uri, null)
            }
        }
    }
}
