/*
 * Copyright (C) 2014 The Android Open Source Project
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package co.aospa.dolby.amazon.widget

import android.content.Context
import android.util.AttributeSet
import android.view.LayoutInflater
import android.widget.LinearLayout
import android.widget.Switch
import android.widget.TextView
import co.aospa.dolby.amazon.R

class SwitchBar @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) :
    LinearLayout(context, attrs) {

    private val textView: TextView
    private val switch: Switch
    private val backgroundColor: Int
    private val backgroundActivatedColor: Int

    var onSwitchChanged: ((Boolean) -> Unit)? = null

    var isChecked: Boolean
        get() = switch.isChecked
        set(value) {
            switch.isChecked = value
            updateState(value)
        }

    init {
        LayoutInflater.from(context).inflate(R.layout.switch_bar, this)
        isFocusable = true
        isClickable = true

        val a = context.obtainStyledAttributes(attrs, R.styleable.SwitchBar)
        backgroundColor = a.getColor(R.styleable.SwitchBar_switchBarBackgroundColor, 0)
        backgroundActivatedColor =
            a.getColor(R.styleable.SwitchBar_switchBarBackgroundActivatedColor, 0)
        val marginStart = a.getDimensionPixelSize(R.styleable.SwitchBar_switchBarMarginStart, 0)
        val marginEnd = a.getDimensionPixelSize(R.styleable.SwitchBar_switchBarMarginEnd, 0)
        a.recycle()

        textView = findViewById(R.id.switch_text)
        (textView.layoutParams as MarginLayoutParams).marginStart = marginStart
        switch = findViewById(R.id.switch_widget)
        switch.isSaveEnabled = false
        switch.isFocusable = false
        switch.isClickable = false
        (switch.layoutParams as MarginLayoutParams).marginEnd = marginEnd

        setOnClickListener {
            val checked = !switch.isChecked
            isChecked = checked
            onSwitchChanged?.invoke(checked)
        }
        updateState(false)
    }

    override fun setEnabled(enabled: Boolean) {
        super.setEnabled(enabled)
        textView.isEnabled = enabled
        switch.isEnabled = enabled
    }

    private fun updateState(checked: Boolean) {
        setBackgroundColor(if (checked) backgroundActivatedColor else backgroundColor)
        textView.setText(if (checked) R.string.dolby_on else R.string.dolby_off)
    }
}
