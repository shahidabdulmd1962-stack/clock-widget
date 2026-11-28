package com.example.clockwidget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val pad = (24 * resources.displayMetrics.density).toInt()

        val title = TextView(this).apply {
            setText(R.string.app_name)
            textSize = 28f
        }
        val hint = TextView(this).apply {
            setText(R.string.how_to)
            textSize = 16f
            setPadding(0, pad / 2, 0, pad)
        }
        val button = Button(this).apply {
            setText(R.string.add_widget)
            setOnClickListener { pinWidget() }
        }

        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(pad, pad, pad, pad)
            addView(title)
            addView(hint)
            addView(button)
        })
    }

    private fun pinWidget() {
        val manager = AppWidgetManager.getInstance(this)
        if (manager.isRequestPinAppWidgetSupported) {
            manager.requestPinAppWidget(
                ComponentName(this, ClockWidgetProvider::class.java), null, null
            )
        } else {
            Toast.makeText(this, R.string.how_to, Toast.LENGTH_LONG).show()
        }
    }
}
