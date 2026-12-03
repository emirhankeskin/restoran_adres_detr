package com.adresdefteri.app

import android.Manifest
import android.app.AlertDialog
import android.app.role.RoleManager
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Looper
import android.provider.Settings
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.Executors

class MainActivity : ComponentActivity() {
    private val io = Executors.newSingleThreadExecutor()
    private lateinit var database: CustomerDatabase
    private lateinit var search: EditText
    private lateinit var resultLabel: TextView
    private lateinit var cards: LinearLayout
    private lateinit var callRoleTitle: TextView
    private lateinit var callRoleDescription: TextView
    private lateinit var callRoleButton: TextView
    private lateinit var overlayPermissionLabel: TextView
    private var customers: List<Customer> = emptyList()
    private var pendingCoordinateFields: Pair<EditText, EditText>? = null

    private val roleLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        updateCallRoleCard()
    }
    private val locationPermissions = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
        val fields = pendingCoordinateFields
        if (fields != null && grants.values.any { it }) obtainCurrentLocation(fields.first, fields.second)
        else toast("Konum izni verilmedi.")
    }
    private val exportFile = registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) exportBackup(uri)
    }
    private val importFile = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) importBackup(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        database = CustomerDatabase.get(this)
        buildScreen()
        refresh()
        updateCallRoleCard()
        maybeRequestCallRoleOnFirstOpen()
        openPrefilledCustomer(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        openPrefilledCustomer(intent)
    }

    override fun onResume() {
        super.onResume()
        if (::callRoleTitle.isInitialized) updateCallRoleCard()
        if (::overlayPermissionLabel.isInitialized) updateOverlayPermissionLabel()
    }

    private fun buildScreen() {
        window.statusBarColor = Color.rgb(246, 247, 243)
        window.navigationBarColor = Color.rgb(246, 247, 243)
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(PAGE)
            setPadding(dp(20), dp(16), dp(20), dp(12))
        }
        val scroll = ScrollView(this).apply { clipToPadding = false; isFillViewport = false }
        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; clipChildren = false; clipToPadding = false }

        val top = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val mark = TextView(this).apply {
            text = "R"
            gravity = Gravity.CENTER
            textSize = 21f
            setTextColor(Color.WHITE)
            setTypeface(typeface, Typeface.BOLD)
            background = rounded(GREEN, 17)
        }
        top.addView(mark, LinearLayout.LayoutParams(dp(48), dp(48)))
        val titleBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(12), 0, 0, 0) }
        titleBox.addView(label("RESTORAN", 10f, MUTED, bold = true, tracking = .16f))
        titleBox.addView(label("Müşteri defteri", 20f, INK, bold = true))
        top.addView(titleBox, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        val backupMenu = TextView(this).apply {
            text = "⋯"
            gravity = Gravity.CENTER
            textSize = 24f
            setTextColor(INK)
            background = rounded(WHITE, 15, BORDER)
            setOnClickListener { showBackupMenu() }
        }
        top.addView(backupMenu, LinearLayout.LayoutParams(dp(44), dp(44)))
        content.addView(top)

        content.addView(label("Telefon çalınca adresi hemen gör.", 25f, INK, bold = true).apply {
            setPadding(0, dp(24), 0, dp(3))
        })
        content.addView(label("Müşteriyi isim, telefon ya da adresle ara.", 14f, MUTED).apply { setPadding(0, 0, 0, dp(17)) })

        val roleCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(15), dp(14), dp(14))
            background = rounded(GREEN, 19)
            setOnClickListener { requestCallRole() }
        }
        val roleTop = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val roleDot = TextView(this).apply {
            text = "☎"
            gravity = Gravity.CENTER
            textSize = 17f
            setTextColor(GREEN)
            background = rounded(0xFFE2F0E5.toInt(), 13)
        }
        roleTop.addView(roleDot, LinearLayout.LayoutParams(dp(39), dp(39)))
        val roleCopy = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(11), 0, dp(8), 0) }
        callRoleTitle = label("Arama bilgisi kapalı", 15f, WHITE, bold = true)
        callRoleDescription = label("Gelen aramada müşteri kartını açmak için etkinleştir.", 12f, 0xFFD2E3D8.toInt())
        roleCopy.addView(callRoleTitle)
        roleCopy.addView(callRoleDescription.apply { setPadding(0, dp(3), 0, 0) })
        roleTop.addView(roleCopy, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        callRoleButton = label("Aç", 13f, WHITE, bold = true).apply {
            gravity = Gravity.CENTER
            background = rounded(0xFF316D53.toInt(), 11)
            setPadding(dp(14), dp(9), dp(14), dp(9))
        }
        roleTop.addView(callRoleButton)
        roleCard.addView(roleTop)
        content.addView(roleCard, marginParams(bottom = 15))

        overlayPermissionLabel = label("Arama ekranında müşteri kartını gösterme iznini aç", 12f, GREEN, bold = true).apply {
            gravity = Gravity.CENTER
            background = rounded(MINT, 13)
            setPadding(dp(14), dp(13), dp(14), dp(13))
            setOnClickListener { requestOverlayPermission() }
        }
        content.addView(overlayPermissionLabel, marginParams(bottom = 15))
        updateOverlayPermissionLabel()

        val searchBox = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), 0, dp(12), 0)
            background = rounded(WHITE, 15, BORDER)
        }
        searchBox.addView(label("⌕", 26f, MUTED), LinearLayout.LayoutParams(dp(30), ViewGroup.LayoutParams.WRAP_CONTENT))
        search = EditText(this).apply {
            hint = "İsim, telefon veya adres"
            setSingleLine(true)
            textSize = 14f
            setTextColor(INK)
            setHintTextColor(0xFF98A19B.toInt())
            background = null
            setPadding(dp(4), dp(13), 0, dp(13))
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = render()
                override fun afterTextChanged(s: Editable?) = Unit
            })
        }
        searchBox.addView(search, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        searchBox.addView(label("ARA", 9f, MUTED, bold = true, tracking = .12f))
        content.addView(searchBox, marginParams(bottom = 14))

        val countRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        countRow.addView(label("MÜŞTERİLER", 10f, MUTED, bold = true, tracking = .13f), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        resultLabel = label("0 kayıt", 11f, MUTED)
        countRow.addView(resultLabel)
        content.addView(countRow, marginParams(bottom = 10))

        cards = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; clipChildren = false }
        content.addView(cards)
        content.addView(label("Not: Android rehberine kayıtlı numaralarda Android bu uygulamayı arama sırasında çağırmayabilir. Müşterileri burada saklayın.", 11f, MUTED).apply {
            setPadding(dp(2), dp(13), dp(2), dp(13))
        })
        scroll.addView(content)
        root.addView(scroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        val addButton = TextView(this).apply {
            text = "+   Yeni müşteri"
            gravity = Gravity.CENTER
            textSize = 15f
            setTextColor(Color.WHITE)
            setTypeface(typeface, Typeface.BOLD)
            background = rounded(GREEN, 16)
            setOnClickListener { editCustomer(null) }
        }
        root.addView(addButton, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(54)).apply { topMargin = dp(8) })
        setContentView(root)
    }

    private fun updateCallRoleCard() {
        val manager = getSystemService(RoleManager::class.java)
        val enabled = manager?.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING) == true && manager.isRoleHeld(RoleManager.ROLE_CALL_SCREENING)
        callRoleTitle.text = if (enabled) "Arama tanıma açık" else "Arama bilgisini aç"
        val lastEvent = getSharedPreferences("call-diagnostics", MODE_PRIVATE).getLong("last_event_at", 0L)
        val hadMatch = getSharedPreferences("call-diagnostics", MODE_PRIVATE).getBoolean("last_match", false)
        callRoleDescription.text = when {
            !enabled -> "Android izni gerekli. Bir kez etkinleştirmen yeterli."
            lastEvent > 0L && hadMatch -> "Son aramada kayıt bulundu; kart açılmalı."
            lastEvent > 0L -> "Son aramada defterde numara eşleşmedi. Kaydı içe aktar ya da ekle."
            else -> "Gelen aramada kayıtlı müşteriyi ekranda gösterir."
        }
        callRoleButton.text = if (enabled) "AÇIK" else "Etkinleştir"
        callRoleButton.background = rounded(if (enabled) 0xFF316D53.toInt() else 0xFFB67B32.toInt(), 11)
    }

    private fun updateOverlayPermissionLabel() {
        val allowed = Settings.canDrawOverlays(this)
        overlayPermissionLabel.text = if (allowed)
            "Arama ekranı kart izni açık · değiştirmek için dokun"
        else "Arama ekranında müşteri kartını göstermek için izin ver"
    }

    private fun requestOverlayPermission() {
        if (Settings.canDrawOverlays(this)) {
            toast("Arama ekranı kart izni zaten açık.")
            return
        }
        AlertDialog.Builder(this)
            .setTitle("Arama ekranı kart izni")
            .setMessage("Arama geldiğinde müşteri adı ve adresini telefon ekranının üzerinde göstermek için Android'in 'Diğer uygulamaların üzerinde göster' iznini açın.")
            .setNegativeButton("Daha sonra", null)
            .setPositiveButton("Ayarları aç") { _, _ ->
                runCatching {
                    startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:$packageName")))
                }.onFailure { toast("İzin ayarları açılamadı.") }
            }
            .show()
    }

    private fun maybeRequestCallRoleOnFirstOpen() {
        val manager = getSystemService(RoleManager::class.java) ?: return
        if (!manager.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING) || manager.isRoleHeld(RoleManager.ROLE_CALL_SCREENING)) return
        val prefs = getSharedPreferences("setup", MODE_PRIVATE)
        if (!prefs.getBoolean("role_prompt_shown", false)) {
            prefs.edit().putBoolean("role_prompt_shown", true).apply()
            window.decorView.postDelayed({ requestCallRole() }, 500)
        }
    }

    private fun requestCallRole() {
        val manager = getSystemService(RoleManager::class.java)
        if (manager == null || !manager.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING)) {
            AlertDialog.Builder(this).setMessage("Bu telefonda Android çağrı tanıma rolü desteklenmiyor.").setPositiveButton("Tamam", null).show()
            return
        }
        if (manager.isRoleHeld(RoleManager.ROLE_CALL_SCREENING)) {
            AlertDialog.Builder(this).setMessage("Arama tanıma açık. Tanımadığı numaralarda kayıtlı müşterinin adı ve adresi gösterilir.")
                .setPositiveButton("Tamam", null).show()
        } else roleLauncher.launch(manager.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING))
    }

    private fun refresh() {
        io.execute {
            val result = runCatching { database.customers().all() }.getOrDefault(emptyList())
            runOnUiThread { customers = result; render() }
        }
    }

    private fun render() {
        if (!::cards.isInitialized) return
        val q = search.text?.toString()?.trim()?.lowercase(Locale.forLanguageTag("tr-TR")).orEmpty()
        val digits = normalizePhone(q)
        val found = customers.filter { item ->
            q.isBlank() || listOf(item.name, item.phone, item.address).any { it.lowercase(Locale.forLanguageTag("tr-TR")).contains(q) } ||
                (digits.isNotEmpty() && normalizePhone(item.phone).contains(digits))
        }
        resultLabel.text = "${found.size} kayıt"
        cards.removeAllViews()
        if (found.isEmpty()) {
            val empty = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(dp(20), dp(27), dp(20), dp(27))
                background = rounded(WHITE, 18, BORDER)
            }
            empty.addView(label(if (customers.isEmpty()) "Henüz müşteri yok" else "Sonuç bulunamadı", 17f, INK, bold = true))
            empty.addView(label(if (customers.isEmpty()) "İlk müşteri kaydını ekleyerek başlayın." else "Başka bir isim ya da numara deneyin.", 12f, MUTED).apply { setPadding(0, dp(6), 0, 0) })
            cards.addView(empty, marginParams(bottom = 10))
        }
        found.forEach { cards.addView(customerCard(it), marginParams(bottom = 10)) }
    }

    private fun customerCard(customer: Customer): View {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(15), dp(14), dp(15), dp(13))
            background = rounded(WHITE, 18, BORDER)
        }
        val top = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val avatar = TextView(this).apply {
            text = customer.name.trim().split(Regex("\\s+")).take(2).mapNotNull { it.firstOrNull()?.toString() }.joinToString("").uppercase(Locale.forLanguageTag("tr-TR"))
            gravity = Gravity.CENTER
            textSize = 13f
            setTextColor(GREEN)
            setTypeface(typeface, Typeface.BOLD)
            background = rounded(MINT, 13)
        }
        top.addView(avatar, LinearLayout.LayoutParams(dp(42), dp(42)))
        val details = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(11), 0, 0, 0) }
        details.addView(label(customer.name, 16f, INK, bold = true))
        details.addView(label(customer.phone, 12f, GREEN).apply { setPadding(0, dp(2), 0, 0) })
        top.addView(details, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        val edit = TextView(this).apply {
            text = "Düzenle"
            textSize = 11f
            setTextColor(MUTED)
            setPadding(dp(8), dp(8), 0, dp(8))
            setOnClickListener { editCustomer(customer) }
        }
        top.addView(edit)
        card.addView(top)

        val locationText = customer.address.ifBlank {
            if (customer.latitude != null && customer.longitude != null) "Konum kaydedildi · Haritada aç" else "Adres eklenmemiş"
        }
        card.addView(label(locationText, 13f, 0xFF59645D.toInt()).apply {
            setPadding(dp(53), dp(8), 0, dp(11))
            maxLines = 3
        })
        val actions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        actions.addView(actionButton("☎  Ara", primary = true) {
            startActivity(Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", customer.phone, null)))
        }, LinearLayout.LayoutParams(0, dp(42), 1f).apply { marginEnd = dp(5) })
        actions.addView(actionButton("⌖  Harita", primary = false) { openMap(customer) }, LinearLayout.LayoutParams(0, dp(42), 1f).apply { marginStart = dp(5) })
        card.addView(actions)
        return card
    }

    private fun editCustomer(existing: Customer?, prefillPhone: String? = null) {
        val body = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(22), dp(4), dp(22), 0) }
        val name = field("Ad soyad", existing?.name.orEmpty()).also(body::addView)
        val phone = field("Telefon", existing?.phone ?: prefillPhone.orEmpty(), phone = true).also(body::addView)
        val address = field("Teslimat adresi", existing?.address.orEmpty(), multiline = true).also(body::addView)
        val latitude = field("Enlem (isteğe bağlı)", existing?.latitude?.toString().orEmpty(), decimal = true).also(body::addView)
        val longitude = field("Boylam (isteğe bağlı)", existing?.longitude?.toString().orEmpty(), decimal = true).also(body::addView)
        body.addView(label("Müşterinin adresindeyken bu düğmeyle telefonun bulunduğu noktayı kaydet.", 11f, MUTED).apply {
            setPadding(0, 0, 0, dp(8))
        })
        body.addView(actionButton("⌖  Bu konumu kaydet", primary = false) {
            requestOrGetLocation(latitude, longitude)
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(43)).apply { bottomMargin = dp(12) })
        val scroll = ScrollView(this).apply { addView(body) }
        val dialog = AlertDialog.Builder(this)
            .setTitle(if (existing == null) "Yeni müşteri" else "Müşteriyi düzenle")
            .setView(scroll)
            .setNegativeButton("Vazgeç", null)
            .setNeutralButton("Haritada ara") { _, _ -> openMap(address.text.toString()) }
            .setPositiveButton("Kaydet", null)
            .create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val cleanName = name.text.toString().trim()
                val cleanPhone = phone.text.toString().trim()
                val cleanAddress = address.text.toString().trim()
                val latText = latitude.text.toString().trim().replace(',', '.')
                val lonText = longitude.text.toString().trim().replace(',', '.')
                val lat = latText.toDoubleOrNull()
                val lon = lonText.toDoubleOrNull()
                if (cleanName.isBlank() || cleanPhone.isBlank() || (cleanAddress.isBlank() && (lat == null || lon == null))) {
                    name.error = "Ad ve telefon gerekli; adresi yazın ya da konum kaydedin"
                    return@setOnClickListener
                }
                if ((latText.isNotEmpty() || lonText.isNotEmpty()) && (lat == null || lon == null || lat !in -90.0..90.0 || lon !in -180.0..180.0)) {
                    latitude.error = "Enlem ve boylamı geçerli biçimde birlikte girin"
                    return@setOnClickListener
                }
                val record = Customer(existing?.id ?: 0, cleanName, cleanPhone, cleanAddress, lat, lon)
                dialog.dismiss()
                io.execute { database.customers().save(record); refresh() }
            }
        }
        dialog.show()
    }

    private fun field(hint: String, value: String, multiline: Boolean = false, phone: Boolean = false, decimal: Boolean = false) = EditText(this).apply {
        this.hint = hint
        setText(value)
        textSize = 14f
        setTextColor(INK)
        setHintTextColor(MUTED)
        setSingleLine(!multiline)
        if (phone) inputType = android.text.InputType.TYPE_CLASS_PHONE
        if (decimal) inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL or android.text.InputType.TYPE_NUMBER_FLAG_SIGNED
        if (multiline) { minLines = 2; gravity = Gravity.TOP }
        setPadding(dp(12), dp(9), dp(12), dp(9))
        background = rounded(0xFFF8F9F6.toInt(), 11, BORDER)
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(10) }
    }

    private fun openPrefilledCustomer(source: Intent?) {
        val phone = source?.getStringExtra(EXTRA_PREFILL_PHONE)?.takeIf { it.isNotBlank() } ?: return
        source.removeExtra(EXTRA_PREFILL_PHONE)
        window.decorView.post { editCustomer(null, phone) }
    }

    private fun requestOrGetLocation(latitude: EditText, longitude: EditText) {
        pendingCoordinateFields = latitude to longitude
        val fine = checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (fine || coarse) obtainCurrentLocation(latitude, longitude)
        else locationPermissions.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
    }

    @Suppress("MissingPermission", "DEPRECATION")
    private fun obtainCurrentLocation(latitude: EditText, longitude: EditText) {
        val manager = getSystemService(LocationManager::class.java) ?: return toast("Konum servisi kullanılamıyor.")
        val provider = when {
            manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER) -> LocationManager.NETWORK_PROVIDER
            manager.isProviderEnabled(LocationManager.GPS_PROVIDER) -> LocationManager.GPS_PROVIDER
            else -> return toast("Telefonda konum ayarını açıp tekrar deneyin.")
        }
        toast("Konum alınıyor…")
        val onLocation: (Location?) -> Unit = { location ->
            if (location == null) toast("Konum alınamadı. Açık havada tekrar deneyin.")
            else {
                latitude.setText(String.format(Locale.US, "%.6f", location.latitude))
                longitude.setText(String.format(Locale.US, "%.6f", location.longitude))
                toast("Konum kaydedildi. Müşterinin adresindeyken kullanın.")
            }
        }
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                manager.getCurrentLocation(provider, null, mainExecutor, onLocation)
            } else {
                manager.requestSingleUpdate(provider, object : LocationListener {
                    override fun onLocationChanged(location: Location) = onLocation(location)
                    override fun onProviderEnabled(provider: String) = Unit
                    override fun onProviderDisabled(provider: String) = onLocation(null)
                    override fun onStatusChanged(provider: String?, status: Int, extras: android.os.Bundle?) = Unit
                }, Looper.getMainLooper())
            }
        } catch (_: SecurityException) {
            toast("Konum izni verilmedi.")
        } catch (_: IllegalArgumentException) {
            toast("Konum sağlayıcısı bulunamadı.")
        }
    }

    private fun showBackupMenu() {
        AlertDialog.Builder(this).setTitle("Veri yedeği")
            .setItems(arrayOf("Yedeği dışa aktar", "Yedeği içe aktar")) { _, which ->
                if (which == 0) exportFile.launch("musteri-defteri.json") else importFile.launch(arrayOf("application/json", "text/*"))
            }.show()
    }

    private fun openMap(customer: Customer) {
        val query = if (customer.latitude != null && customer.longitude != null) "${customer.latitude},${customer.longitude}" else customer.address
        openMap(query)
    }

    private fun openMap(addressOrCoordinates: String) {
        if (addressOrCoordinates.isBlank()) return
        val uri = Uri.parse("https://www.google.com/maps/search/?api=1&query=${Uri.encode(addressOrCoordinates)}")
        runCatching { startActivity(Intent(Intent.ACTION_VIEW, uri)) }
            .onFailure { AlertDialog.Builder(this).setMessage("Harita uygulaması açılamadı.").setPositiveButton("Tamam", null).show() }
    }

    private fun exportBackup(uri: Uri) {
        io.execute {
            val data = runCatching { database.customers().all() }.getOrDefault(emptyList())
            val array = JSONArray()
            data.forEach { item -> array.put(JSONObject().apply {
                put("id", item.id); put("name", item.name); put("phone", item.phone); put("address", item.address)
                if (item.latitude != null) put("latitude", item.latitude)
                if (item.longitude != null) put("longitude", item.longitude)
            }) }
            val result = runCatching { contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(array.toString(2)) } }
            runOnUiThread { toast(if (result.isSuccess) "Yedek oluşturuldu." else "Yedek oluşturulamadı.") }
        }
    }

    private fun importBackup(uri: Uri) {
        io.execute {
            val message = runCatching {
                val text = contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: error("Dosya açılamadı")
                val array = JSONArray(text)
                val current = database.customers().all().toMutableList()
                var added = 0
                for (index in 0 until array.length()) {
                    val obj = array.optJSONObject(index) ?: continue
                    val name = obj.optString("name").trim()
                    val phone = obj.optString("phone").trim()
                    val address = obj.optString("address").trim()
                    if (name.isBlank() || phone.isBlank() || address.isBlank()) continue
                    val old = current.firstOrNull { normalizePhone(it.phone) == normalizePhone(phone) && it.address.equals(address, true) }
                    val customer = Customer(old?.id ?: 0, name, phone, address, obj.optionalDouble("latitude"), obj.optionalDouble("longitude"))
                    val id = database.customers().save(customer)
                    val saved = customer.copy(id = if (id > 0) id else customer.id)
                    current.removeAll { it.id == saved.id }
                    current.add(saved)
                    added++
                }
                "$added kayıt yüklendi."
            }.getOrElse { "Yedek okunamadı: ${it.message ?: "geçersiz dosya"}" }
            refresh()
            runOnUiThread { toast(message) }
        }
    }

    private fun JSONObject.optionalDouble(key: String): Double? {
        if (!has(key) || isNull(key)) return null
        return optString(key).replace(',', '.').toDoubleOrNull()
    }

    private fun label(text: String, size: Float, color: Int, bold: Boolean = false, tracking: Float = 0f) = TextView(this).apply {
        this.text = text
        textSize = size
        setTextColor(color)
        letterSpacing = tracking
        if (bold) setTypeface(typeface, Typeface.BOLD)
    }

    private fun actionButton(text: String, primary: Boolean, action: () -> Unit) = TextView(this).apply {
        this.text = text
        gravity = Gravity.CENTER
        textSize = 13f
        setTypeface(typeface, Typeface.BOLD)
        setTextColor(if (primary) Color.WHITE else GREEN)
        background = rounded(if (primary) GREEN else 0xFFEBF2EA.toInt(), 12)
        setOnClickListener { action() }
    }

    private fun rounded(color: Int, radiusDp: Int, stroke: Int? = null) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radiusDp).toFloat()
        if (stroke != null) setStroke(dp(1), stroke)
    }

    private fun marginParams(bottom: Int = 0) = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(bottom) }
    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
    private fun toast(message: String) = android.widget.Toast.makeText(this, message, android.widget.Toast.LENGTH_SHORT).show()

    companion object {
        const val EXTRA_PREFILL_PHONE = "prefill_customer_phone"
        private const val PAGE = 0xFFF6F7F3.toInt()
        private const val INK = 0xFF17231F.toInt()
        private const val GREEN = 0xFF174B3A.toInt()
        private const val MINT = 0xFFE7F0E8.toInt()
        private const val MUTED = 0xFF7A8580.toInt()
        private const val WHITE = 0xFFFFFFFF.toInt()
        private const val BORDER = 0xFFE5EAE5.toInt()
    }
}
