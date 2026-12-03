package com.adresdefteri.app

import android.content.Intent
import android.telecom.Call
import android.telecom.CallScreeningService
import android.util.Log
import android.provider.Settings

class CustomerCallScreeningService : CallScreeningService() {
    override fun onScreenCall(callDetails: Call.Details) {
        if (callDetails.callDirection != Call.Details.DIRECTION_INCOMING) return

        // Let the phone ring immediately. Android requires a response within five seconds.
        respondToCall(callDetails, CallResponse.Builder()
            .setDisallowCall(false)
            .setRejectCall(false)
            .setSilenceCall(false)
            .setSkipCallLog(false)
            .setSkipNotification(false)
            .build())

        val number = callDetails.handle?.schemeSpecificPart ?: return
        try {
            // Keep the lookup and launch in this system-bound callback so Android
            // can associate the caller-ID screen with the incoming call.
            val key = normalizePhone(number)
            val customer = CustomerDatabase.get(applicationContext).customers().all()
                .firstOrNull { normalizePhone(it.phone) == key }
            getSharedPreferences("call-diagnostics", MODE_PRIVATE).edit()
                .putLong("last_event_at", System.currentTimeMillis())
                .putString("last_number", key)
                .putBoolean("last_match", customer != null)
                .apply()
            if (Settings.canDrawOverlays(applicationContext)) {
                CallerOverlay.show(applicationContext, customer, number)
                Log.i(TAG, "Caller overlay requested; customer match=${customer != null}")
                return
            }
            val intent = Intent(applicationContext, CallInfoActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                putExtra(CallInfoActivity.EXTRA_FOUND, customer != null)
                putExtra(CallInfoActivity.EXTRA_NAME, customer?.name.orEmpty())
                putExtra(CallInfoActivity.EXTRA_PHONE, customer?.phone ?: number)
                putExtra(CallInfoActivity.EXTRA_ADDRESS, customer?.address.orEmpty())
                putExtra(CallInfoActivity.EXTRA_LATITUDE, customer?.latitude ?: Double.NaN)
                putExtra(CallInfoActivity.EXTRA_LONGITUDE, customer?.longitude ?: Double.NaN)
            }
            startActivity(intent)
            Log.i(TAG, "Caller card opened; customer match=${customer != null}")
        } catch (error: Exception) {
            Log.e(TAG, "Could not open the caller card", error)
        }
    }

    companion object { private const val TAG = "CustomerCallScreening" }
}
