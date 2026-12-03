package com.adresdefteri.app

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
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
        showCaller(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        showCaller(intent)
    }

    private fun showCaller(callIntent: Intent) {
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        window.statusBarColor = DARK
        window.navigationBarColor = DARK

        val name = callIntent.getStringExtra(EXTRA_NAME).orEmpty().ifBlank { "Kayıtlı müşteri" }
        val phone = callIntent.getStringExtra(EXTRA_PHONE).orEmpty()
        val address = callIntent.getStringExtra(EXTRA_ADDRESS).orEmpty()
        val found = callIntent.getBooleanExtra(EXTRA_FOUND, true)
        val latitude = callIntent.getDoubleExtra(EXTRA_LATITUDE, Double.NaN)
        val longitude = callIntent.getDoubleExtra(EXTRA_LONGITUDE, Double.NaN)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(28), dp(24), dp(24))
            setBackgroundColor(DARK)
        }
        val badge = TextView(this).apply {
            text = if (found) "●   GELEN ARAMA · MÜŞTERİ KAYDI" else "●   GELEN ARAMA · KAYIT YOK"
            textSize = 11f
            letterSpacing = .08f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(0xFFC1E0C8.toInt())
            setPadding(dp(13), dp(11), dp(13), dp(11))
            background = rounded(0xFF24513E.toInt(), 30)
        }
        root.addView(badge, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        root.addView(TextView(this).apply {
            text = if (found) name else "Bu numara kayıtlı değil"
            textSize = 31f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.WHITE)
            maxLines = 2
            setPadding(0, dp(27), 0, dp(5))
        })
        root.addView(TextView(this).apply {
            text = phone
            textSize = 17f
            setTextColor(0xFFD0DDD4.toInt())
        })

        val addressCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(17), dp(18), dp(19))
            background = rounded(Color.WHITE, 19)
        }
        addressCard.addView(TextView(this).apply {
            text = if (found) "TESLİMAT ADRESİ" else "SONRAKİ ADIM"
            textSize = 10f
            letterSpacing = .13f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(0xFF718079.toInt())
        })
        addressCard.addView(TextView(this).apply {
            text = if (found) address.ifBlank { "Adres yazılmamış. Konum ekleyebilir ya da adresi düzenleyebilirsiniz." } else "Arayan numara müşteri defterinde yok. Bu ekran arama tanımanın çalıştığını gösteriyor."
            textSize = 18f
            setTextColor(0xFF17231F.toInt())
            setPadding(0, dp(9), 0, 0)
        })
        root.addView(addressCard, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = dp(24)
        })
        root.addView(TextView(this).apply {
            text = "Müşteri kartı arama sırasında açıldı."
            textSize = 12f
            setTextColor(0xFFB6C8BC.toInt())
            setPadding(dp(2), dp(14), 0, 0)
        })
        val spacer = android.view.View(this)
        root.addView(spacer, LinearLayout.LayoutParams(1, 0, 1f))

        val mapButton = Button(this).apply {
            text = if (found) "Google Maps'te aç" else "Yeni müşteri kaydet"
            textSize = 15f
            isAllCaps = false
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(DARK)
            background = rounded(0xFFE5F0E5.toInt(), 14)
            setOnClickListener {
                if (found) {
                    val query = if (latitude.isFinite() && longitude.isFinite()) "$latitude,$longitude" else address
                    val mapIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/maps/search/?api=1&query=${Uri.encode(query)}"))
                    runCatching { startActivity(mapIntent) }
                } else {
                    startActivity(Intent(this@CallInfoActivity, MainActivity::class.java)
                        .putExtra(MainActivity.EXTRA_PREFILL_PHONE, phone)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP))
                }
            }
        }
        root.addView(mapButton, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(54)))
        val closeButton = TextView(this).apply {
            text = "KAPAT"
            gravity = Gravity.CENTER
            textSize = 11f
            letterSpacing = .12f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(0xFFD0DDD4.toInt())
            setPadding(0, dp(15), 0, dp(5))
            setOnClickListener { finish() }
        }
        root.addView(closeButton)
        setContentView(root)
    }

    private fun rounded(color: Int, radiusDp: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radiusDp).toFloat()
    }
    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    companion object {
        const val EXTRA_NAME = "customer_name"
        const val EXTRA_PHONE = "customer_phone"
        const val EXTRA_ADDRESS = "customer_address"
        const val EXTRA_LATITUDE = "customer_latitude"
        const val EXTRA_LONGITUDE = "customer_longitude"
        const val EXTRA_FOUND = "customer_found"
        private const val DARK = 0xFF10251F.toInt()
    }
}
