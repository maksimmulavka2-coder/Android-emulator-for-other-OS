package com.homelvm

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Button

class MainActivity : Activity() {
    private var nativeReady = false
    private var nativeError = "Native library has not been loaded."

    private external fun nativeRunCpuTest(): String

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(28, 48, 28, 28)
            setBackgroundColor(Color.rgb(12, 18, 29))
        }

        fun label(value: String, size: Float, color: Int = Color.WHITE) =
            TextView(this).apply {
                text = value
                textSize = size
                setTextColor(color)
                setPadding(0, 10, 0, 10)
            }

        layout.addView(label("HOMELVM", 28f))
        layout.addView(label("Virtual Computer Lab • v0.1.1", 14f, Color.LTGRAY))
        layout.addView(label("HomelCPU — custom 32-bit teaching ISA", 17f))

        val engineStatus = label("Checking native CPU engine…", 14f, Color.LTGRAY)
        layout.addView(engineStatus)

        val output = label("CPU self-test has not run yet.", 15f)
        layout.addView(output)

        val testButton = Button(this).apply {
            text = "RUN CPU SELF-TEST"
            isEnabled = false
            setOnClickListener {
                try {
                    output.text = nativeRunCpuTest()
                } catch (e: Throwable) {
                    output.text = "CPU test error: ${e.javaClass.simpleName}: ${e.message}"
                }
            }
        }
        layout.addView(testButton)

        layout.addView(label(
            "Prototype only: ISO boot and Windows/Linux guests are not implemented in this version.",
            13f, Color.LTGRAY
        ))

        // Load native code only after the Android UI exists. A missing .so
        // must show a diagnostic instead of closing the app during class init.
        try {
            System.loadLibrary("homelcpu")
            nativeReady = true
            engineStatus.text = "Native HomelCPU library: LOADED"
            engineStatus.setTextColor(Color.rgb(90, 190, 150))
            testButton.isEnabled = true
        } catch (e: Throwable) {
            nativeError = "${e.javaClass.simpleName}: ${e.message}"
            engineStatus.text = "Native engine unavailable"
            engineStatus.setTextColor(Color.RED)
            output.text = "Library loading failed:\n" + nativeError
        }

        setContentView(layout)
    }
}
