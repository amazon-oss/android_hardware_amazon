/*
 * Copyright (C) 2023-24 Paranoid Android
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package co.aospa.dolby.amazon

import android.os.Bundle
import androidx.fragment.app.FragmentActivity
import co.aospa.dolby.amazon.preference.DolbySettingsFragment
import co.aospa.dolby.amazon.widget.SwitchBar

private const val TAG = "DolbyActivity"

class DolbyActivity : FragmentActivity() {

    val switchBar: SwitchBar by lazy { findViewById<SwitchBar>(R.id.switch_bar) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        actionBar?.setDisplayHomeAsUpEnabled(true)
        setContentView(R.layout.dolby_activity)
        if (savedInstanceState == null) {
            supportFragmentManager
                .beginTransaction()
                .replace(R.id.content_frame, DolbySettingsFragment(), TAG)
                .commit()
        }
    }

    override fun onNavigateUp(): Boolean {
        finish()
        return true
    }
}
