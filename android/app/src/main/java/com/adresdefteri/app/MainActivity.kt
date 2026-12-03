package com.adresdefteri.app

import android.app.AlertDialog
import android.app.role.RoleManager
import android.content.Intent
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.ComponentActivity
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
    private var customers: List<Customer> = emptyList()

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
    }

    private fun buildScreen() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(18, 20, 18, 12)
            setBackgroundColor(0xFFF3F5F2.toInt())
        }
        val heading = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = android.view.Gravity.CENTER_VERTICAL }
        heading.addView(TextView(this).apply {
            text = "Müşteri Defteri"
            textSize = 23f
            setTextColor(0xFF17231F.toInt())
            setTypeface(typeface, Typeface.BOLD)
        }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        heading.addView(button("+ Müşteri ekle") { editCustomer(null) })
        root.addView(heading)

        val actions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        actions.addView(button("Arama tanımayı aç") { requestCallRole() }, weightedParams())
        actions.addView(button("Yedek al") { exportFile.launch("musteri-defteri.json") }, weightedParams())
        actions.addView(button("Yedek yükle") { importFile.launch(arrayOf("application/json", "text/*")) }, weightedParams())
        root.addView(actions)

        search = EditText(this).apply {
            hint = "Ad, telefon veya adres ara"
            setSingleLine(true)
            textSize = 16f
            setPadding(14, 7, 14, 7)
            setBackgroundColor(0xFFFFFFFF.toInt())
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = render()
                override fun afterTextChanged(s: Editable?) = Unit
            })
        }
        root.addView(search, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = 14 })
        resultLabel = TextView(this).apply { textSize = 12f; setTextColor(0xFF77817C.toInt()); setPadding(2, 8, 2, 6) }
        root.addView(resultLabel)
        val scroll = ScrollView(this)
        cards = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(cards)
        root.addView(scroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        root.addView(TextView(this).apply {
            text = "Kayıtlar bu telefonda tutulur • Düzenli yedek alın"
            textSize = 11f
            setTextColor(0xFF87918B.toInt())
            setPadding(0, 8, 0, 0)
        })
        setContentView(root)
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
        resultLabel.text = "${found.size} müşteri"
        cards.removeAllViews()
        if (found.isEmpty()) {
            cards.addView(TextView(this).apply {
                text = if (customers.isEmpty()) "Henüz kayıt yok. Yeni müşteri ekleyin." else "Sonuç bulunamadı. Başka bir arama deneyin."
                textSize = 15f
                setTextColor(0xFF77817C.toInt())
                setPadding(12, 26, 12, 26)
            })
        }
        found.forEach { customer -> cards.addView(customerCard(customer)) }
    }

    private fun customerCard(customer: Customer): View {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(14, 10, 14, 10)
            setBackgroundColor(0xFFFFFFFF.toInt())
        }
        card.addView(TextView(this).apply {
            text = customer.name
            textSize = 18f
            setTextColor(0xFF17231F.toInt())
            setTypeface(typeface, Typeface.BOLD)
        })
        card.addView(TextView(this).apply { text = customer.phone; textSize = 14f; setTextColor(0xFF315F49.toInt()); setPadding(0, 3, 0, 2) })
        card.addView(TextView(this).apply { text = customer.address; textSize = 14f; setTextColor(0xFF4C5850.toInt()); setPadding(0, 2, 0, 4) })
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        row.addView(button("Ara") { startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(customer.phone)}"))) }, weightedParams())
        row.addView(button("Harita") { openMap(customer) }, weightedParams())
        row.addView(button("Düzenle") { editCustomer(customer) }, weightedParams())
        row.addView(button("Sil") {
            AlertDialog.Builder(this).setMessage("${customer.name} kaydı silinsin mi?")
                .setNegativeButton("Vazgeç", null).setPositiveButton("Sil") { _, _ -> io.execute { database.customers().delete(customer.id); refresh() } }.show()
        }, weightedParams())
        card.addView(row)
        return card.apply {
            val params = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            params.bottomMargin = 10
            layoutParams = params
        }
    }

    private fun editCustomer(existing: Customer?) {
        val body = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(22, 2, 22, 0) }
        val name = field("Ad soyad", existing?.name.orEmpty()).also(body::addView)
        val phone = field("Telefon", existing?.phone.orEmpty()).also(body::addView)
        val address = field("Teslimat adresi", existing?.address.orEmpty(), multiline = true).also(body::addView)
        val latitude = field("Enlem (isteğe bağlı)", existing?.latitude?.toString().orEmpty()).also(body::addView)
        val longitude = field("Boylam (isteğe bağlı)", existing?.longitude?.toString().orEmpty()).also(body::addView)
        val scroll = ScrollView(this).apply { addView(body) }
        AlertDialog.Builder(this)
            .setTitle(if (existing == null) "Yeni müşteri" else "Müşteriyi düzenle")
            .setView(scroll)
            .setNegativeButton("Vazgeç", null)
            .setNeutralButton("Haritada ara") { _, _ -> openMap(address.text.toString()) }
            .setPositiveButton("Kaydet", null)
            .create().also { dialog ->
                dialog.setOnShowListener {
                    dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                        val cleanName = name.text.toString().trim()
                        val cleanPhone = phone.text.toString().trim()
                        val cleanAddress = address.text.toString().trim()
                        val latText = latitude.text.toString().trim().replace(',', '.')
                        val lonText = longitude.text.toString().trim().replace(',', '.')
                        val lat = latText.toDoubleOrNull()
                        val lon = lonText.toDoubleOrNull()
                        if (cleanName.isBlank() || cleanPhone.isBlank() || cleanAddress.isBlank()) {
                            name.error = "Ad, telefon ve adres gerekli"; return@setOnClickListener
                        }
                        if ((latText.isNotEmpty() || lonText.isNotEmpty()) && (lat == null || lon == null || lat !in -90.0..90.0 || lon !in -180.0..180.0)) {
                            latitude.error = "Geçerli enlem/boylamı birlikte girin"; return@setOnClickListener
                        }
                        val record = Customer(existing?.id ?: 0, cleanName, cleanPhone, cleanAddress, lat, lon)
                        dialog.dismiss()
                        io.execute { database.customers().save(record); refresh() }
                    }
                }
                dialog.show()
            }
    }

    private fun field(hint: String, value: String, multiline: Boolean = false) = EditText(this).apply {
        this.hint = hint
        setText(value)
        textSize = 15f
        setSingleLine(!multiline)
        if (multiline) minLines = 2
        setPadding(12, 8, 12, 8)
    }

    private fun requestCallRole() {
        val manager = getSystemService(RoleManager::class.java)
        if (manager == null || !manager.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING)) {
            AlertDialog.Builder(this).setMessage("Bu Android sürümünde çağrı tanıma rolü kullanılamıyor.").setPositiveButton("Tamam", null).show()
            return
        }
        if (manager.isRoleHeld(RoleManager.ROLE_CALL_SCREENING)) {
            AlertDialog.Builder(this).setMessage("Müşteri Defteri arama tanıma uygulaması olarak seçili.").setPositiveButton("Tamam", null).show()
        } else startActivityForResult(manager.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING), REQUEST_CALL_ROLE)
    }

    @Deprecated("Role result is checked again when the user returns to this screen")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQUEST_CALL_ROLE && resultCode == RESULT_OK) {
            AlertDialog.Builder(this).setMessage("Arama tanıma açıldı. Gelen aramada kayıtlı numara bulunursa müşteri kartı gösterilir.").setPositiveButton("Tamam", null).show()
        }
    }

    private fun openMap(customer: Customer) {
        val query = if (customer.latitude != null && customer.longitude != null) "${customer.latitude},${customer.longitude}" else customer.address
        openMap(query)
    }

    private fun openMap(addressOrCoordinates: String) {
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
            runCatching { contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(array.toString(2)) } }
            runOnUiThread { toast("Yedek dosyası oluşturuldu.") }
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

    private fun button(text: String, action: () -> Unit) = Button(this).apply {
        this.text = text
        textSize = 12f
        setOnClickListener { action() }
        isAllCaps = false
        minHeight = 42
    }

    private fun weightedParams() = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { setMargins(2, 4, 2, 4) }
    private fun toast(message: String) = android.widget.Toast.makeText(this, message, android.widget.Toast.LENGTH_SHORT).show()

    companion object { private const val REQUEST_CALL_ROLE = 341 }
}
