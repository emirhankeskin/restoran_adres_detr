package com.adresdefteri.app

import android.content.Intent
import android.telecom.Call
import android.telecom.CallScreeningService
import java.util.concurrent.Executors

class CustomerCallScreeningService : CallScreeningService() {
    override fun onScreenCall(callDetails: Call.Details) {
        val response = CallResponse.Builder()
            .setDisallowCall(false)
            .setRejectCall(false)
            .setSkipCallLog(false)
            .setSkipNotification(false)
            .build()
        // Always let the incoming call proceed promptly; customer lookup runs separately.
        respondToCall(callDetails, response)

        if (callDetails.callDirection != Call.Details.DIRECTION_INCOMING) return
        val number = callDetails.handle?.schemeSpecificPart ?: return
        io.execute {
            val key = normalizePhone(number)
            val customer = runCatching {
                CustomerDatabase.get(applicationContext).customers().all()
                    .firstOrNull { normalizePhone(it.phone) == key }
            }.getOrNull() ?: return@execute
            val intent = Intent(applicationContext, CallInfoActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                putExtra(CallInfoActivity.EXTRA_NAME, customer.name)
                putExtra(CallInfoActivity.EXTRA_PHONE, customer.phone)
                putExtra(CallInfoActivity.EXTRA_ADDRESS, customer.address)
                putExtra(CallInfoActivity.EXTRA_LATITUDE, customer.latitude ?: Double.NaN)
                putExtra(CallInfoActivity.EXTRA_LONGITUDE, customer.longitude ?: Double.NaN)
            }
            runCatching { startActivity(intent) }
        }
    }

    companion object { private val io = Executors.newSingleThreadExecutor() }
}
