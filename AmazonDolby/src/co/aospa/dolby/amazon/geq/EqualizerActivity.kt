/*
 * Copyright (C) 2024 Paranoid Android
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package co.aospa.dolby.amazon.geq

import android.os.Bundle
import androidx.fragment.app.FragmentActivity
import co.aospa.dolby.amazon.geq.ui.EqualizerFragment

private const val TAG = "EqualizerActivity"

class EqualizerActivity : FragmentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        actionBar?.setDisplayHomeAsUpEnabled(true)
        if (savedInstanceState == null) {
            supportFragmentManager
                .beginTransaction()
                .replace(android.R.id.content, EqualizerFragment(), TAG)
                .commit()
        }
    }

    override fun onNavigateUp(): Boolean {
        finish()
        return true
    }
}
