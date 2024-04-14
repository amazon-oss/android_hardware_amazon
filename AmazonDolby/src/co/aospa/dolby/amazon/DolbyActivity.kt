/*
 * Copyright (C) 2023-24 Paranoid Android
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package co.aospa.dolby.amazon

import android.os.Bundle
import androidx.fragment.app.FragmentActivity
import co.aospa.dolby.amazon.preference.DolbySettingsFragment

private const val TAG = "DolbyActivity"

class DolbyActivity : FragmentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        actionBar?.setDisplayHomeAsUpEnabled(true)
        if (savedInstanceState == null) {
            supportFragmentManager
                .beginTransaction()
                .replace(android.R.id.content, DolbySettingsFragment(), TAG)
                .commit()
        }
    }

    override fun onNavigateUp(): Boolean {
        finish()
        return true
    }
}
