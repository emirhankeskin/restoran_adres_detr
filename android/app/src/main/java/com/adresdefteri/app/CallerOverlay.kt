package com.adresdefteri.app

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

/** A brief caller card that remains visible above the phone app's incoming-call screen. */
object CallerOverlay {
    private val main = Handler(Looper.getMainLooper())
    private var attachedView: View? = null
    private var attachedManager: WindowManager? = null
    private var dismissTask: Runnable? = null

    fun show(context: Context, customer: Customer?, number: String) {
        val app = context.applicationContext
        if (!Settings.canDrawOverlays(app)) return
        main.post {
            removeCurrent()
            val manager = app.getSystemService(WindowManager::class.java) ?: return@post
            val matched = customer != null
            val card = LinearLayout(app).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(app, 18), dp(app, 15), dp(app, 18), dp(app, 15))
                background = rounded(if (matched) 0xFF174B3A.toInt() else 0xFF303A35.toInt(), dp(app, 18))
                elevation = dp(app, 8).toFloat()
            }
            val title = TextView(app).apply {
                text = if (matched) customer!!.name else "Kayıtlı müşteri bulunamadı"
                textSize = 19f
                setTextColor(Color.WHITE)
                setTypeface(typeface, Typeface.BOLD)
                maxLines = 2
            }
            card.addView(title)
            card.addView(TextView(app).apply {
                text = if (matched) customer!!.phone else number
                textSize = 14f
                setTextColor(0xFFD2E3D8.toInt())
                setPadding(0, dp(app, 3), 0, 0)
            })
            if (matched && !customer!!.address.isBlank()) {
                card.addView(TextView(app).apply {
                    text = customer.address
                    textSize = 15f
                    setTextColor(Color.WHITE)
                    maxLines = 3
                    setPadding(0, dp(app, 9), 0, dp(app, 5))
                })
            }
            val actions = LinearLayout(app).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(app, 8), 0, 0)
            }
            if (matched) {
                val maps = Button(app).apply {
                    text = "Haritada aç"
                    isAllCaps = false
                    setOnClickListener {
                        val query = if (customer!!.latitude != null && customer.longitude != null)
                            "${customer.latitude},${customer.longitude}" else customer.address
                        runCatching {
                            app.startActivity(Intent(Intent.ACTION_VIEW,
                                Uri.parse("https://www.google.com/maps/search/?api=1&query=${Uri.encode(query)}"))
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        }
                        removeCurrent()
                    }
                }
                actions.addView(maps, LinearLayout.LayoutParams(0, dp(app, 46), 1f))
            }
            val close = TextView(app).apply {
                text = "Kapat"
                gravity = Gravity.CENTER
                textSize = 14f
                setTextColor(Color.WHITE)
                setPadding(dp(app, 14), 0, dp(app, 8), 0)
                setOnClickListener { removeCurrent() }
            }
            actions.addView(close, LinearLayout.LayoutParams(
                if (matched) dp(app, 76) else ViewGroupWidth.WRAP_CONTENT,
                dp(app, 46)))
            card.addView(actions)

            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                x = dp(app, 12)
                y = dp(app, 64)
                width = app.resources.displayMetrics.widthPixels - dp(app, 24)
            }
            runCatching {
                manager.addView(card, params)
                attachedManager = manager
                attachedView = card
                dismissTask = Runnable { removeCurrent() }.also { main.postDelayed(it, 45_000L) }
            }
        }
    }

    private fun removeCurrent() {
        dismissTask?.let(main::removeCallbacks)
        dismissTask = null
        val view = attachedView
        val manager = attachedManager
        if (view != null && manager != null) runCatching { manager.removeView(view) }
        attachedView = null
        attachedManager = null
    }

    private fun rounded(color: Int, radius: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = radius.toFloat()
    }

    private fun dp(context: Context, value: Int) = (value * context.resources.displayMetrics.density).toInt()

    private object ViewGroupWidth { const val WRAP_CONTENT = -2 }
}
