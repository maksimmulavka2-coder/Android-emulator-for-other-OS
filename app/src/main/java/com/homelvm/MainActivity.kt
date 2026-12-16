package com.homelvm

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Button

class MainActivity : Activity() {
    private external fun nativeRunCpuTest(): String

    companion object {
        init { System.loadLibrary("homelcpu") }
    }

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
        layout.addView(label("Virtual Computer Lab • v0.1.0", 14f, Color.LTGRAY))
        layout.addView(label("HomelCPU — custom 32-bit teaching ISA", 17f))
        layout.addView(label("QEMU reference backend: planned for 0.2", 13f, Color.LTGRAY))
        val output = label("CPU self-test has not run yet.", 15f)
        layout.addView(output)
        layout.addView(Button(this).apply {
            text = "RUN CPU SELF-TEST"
            setOnClickListener { output.text = nativeRunCpuTest() }
        })
        layout.addView(label(
            "Prototype only: this build does not boot Windows or Linux yet.",
            13f, Color.LTGRAY
        ))
        setContentView(layout)
    }
}
