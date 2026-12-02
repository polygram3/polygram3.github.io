package com.safarsaathi.rides.m01

import android.content.Context
import org.json.JSONObject

internal data class M07PendingAction(val uid: String, val bookingId: String, val actionId: String,
    val operation: String, val paymentMethod: String?, val takeBreak: Boolean?)

/** Only completion and direct receipt can wait for connectivity. PIN verification is never queued. */
internal object M07PendingStore {
    private const val NAME = "m07_pending_actions"
    private fun preferences(context: Context) = context.getSharedPreferences(NAME, Context.MODE_PRIVATE)
    private fun key(action: M07PendingAction) = "${action.uid}_${action.actionId}"

    fun save(context: Context, action: M07PendingAction) {
        require(action.operation == "complete" || action.operation == "receivePayment")
        val value = JSONObject().put("uid", action.uid).put("bookingId", action.bookingId)
            .put("actionId", action.actionId).put("operation", action.operation)
            .put("paymentMethod", action.paymentMethod).put("takeBreak", action.takeBreak)
        preferences(context).edit().putString(key(action), value.toString()).apply()
    }

    fun all(context: Context, uid: String): List<M07PendingAction> =
        preferences(context).all.values.mapNotNull { raw ->
            val value = try { JSONObject(raw as? String ?: return@mapNotNull null) }
                catch (_: Exception) { return@mapNotNull null }
            if (value.optString("uid") != uid) return@mapNotNull null
            val operation = value.optString("operation")
            if (operation != "complete" && operation != "receivePayment") return@mapNotNull null
            M07PendingAction(uid, value.optString("bookingId"), value.optString("actionId"),
                operation, value.optString("paymentMethod").takeIf { it.isNotEmpty() },
                if (value.has("takeBreak") && !value.isNull("takeBreak")) value.optBoolean("takeBreak") else null)
        }

    fun remove(context: Context, action: M07PendingAction) {
        preferences(context).edit().remove(key(action)).apply()
    }
}
