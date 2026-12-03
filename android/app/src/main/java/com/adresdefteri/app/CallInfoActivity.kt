package com.adresdefteri.app

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class CallInfoActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val name = intent.getStringExtra(EXTRA_NAME).orEmpty()
        val phone = intent.getStringExtra(EXTRA_PHONE).orEmpty()
        val address = intent.getStringExtra(EXTRA_ADDRESS).orEmpty()
        val lat = intent.getDoubleExtra(EXTRA_LATITUDE, Double.NaN)
        val lon = intent.getDoubleExtra(EXTRA_LONGITUDE, Double.NaN)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(28, 36, 28, 28)
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(0xFFF3F5F2.toInt())
        }
        root.addView(label("GELEN ARAMA", 12f, 0xFF66816F.toInt()))
        root.addView(label(name.ifBlank { "Kayıtlı müşteri" }, 28f, 0xFF17231F.toInt(), true))
        root.addView(label(phone, 17f, 0xFF315F49.toInt()))
        root.addView(label(address, 17f, 0xFF354139.toInt()))
        val map = Button(this).apply {
            text = "Google Maps'te aç"
            setOnClickListener {
                val query = if (lat.isFinite() && lon.isFinite()) "$lat,$lon" else address
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/maps/search/?api=1&query=${Uri.encode(query)}")))
            }
        }
        root.addView(map, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = 20 })
        root.addView(Button(this).apply { text = "Kapat"; setOnClickListener { finish() } })
        setContentView(root)
    }

    private fun label(text: String, size: Float, color: Int, bold: Boolean = false) = TextView(this).apply {
        this.text = text
        textSize = size
        setTextColor(color)
        if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
        setPadding(0, 8, 0, 8)
    }

    companion object {
        const val EXTRA_NAME = "customer_name"
        const val EXTRA_PHONE = "customer_phone"
        const val EXTRA_ADDRESS = "customer_address"
        const val EXTRA_LATITUDE = "customer_latitude"
        const val EXTRA_LONGITUDE = "customer_longitude"
    }
}
