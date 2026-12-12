package com.tilscan.app

import android.content.Context
import android.content.Intent
import android.os.Bundle

/** Tells Zebra DataWedge to send scans to this app as a broadcast intent. */
object DataWedge {
    const val SCAN_ACTION = "com.tilscan.app.SCAN"
    const val EXTRA_DATA = "com.symbol.datawedge.data_string"

    fun setUpProfile(context: Context) {
        val app = Bundle().apply {
            putString("PACKAGE_NAME", context.packageName)
            putStringArray("ACTIVITY_LIST", arrayOf("*"))
        }
        val profile = Bundle().apply {
            putString("PROFILE_NAME", "Tilscan")
            putString("PROFILE_ENABLED", "true")
            putString("CONFIG_MODE", "CREATE_IF_NOT_EXIST")
            putParcelableArray("APP_LIST", arrayOf(app))
            putParcelableArrayList(
                "PLUGIN_CONFIG",
                arrayListOf(
                    plugin("BARCODE", "scanner_input_enabled" to "true", "scanner_selection" to "auto"),
                    plugin(
                        "INTENT",
                        "intent_output_enabled" to "true",
                        "intent_action" to SCAN_ACTION,
                        "intent_delivery" to "2", // 2 = broadcast
                    ),
                    plugin("KEYSTROKE", "keystroke_output_enabled" to "false"),
                ),
            )
        }
        context.sendBroadcast(
            Intent("com.symbol.datawedge.api.ACTION")
                .putExtra("com.symbol.datawedge.api.SET_CONFIG", profile)
        )
    }

    private fun plugin(name: String, vararg params: Pair<String, String>) = Bundle().apply {
        putString("PLUGIN_NAME", name)
        putString("RESET_CONFIG", "true")
        putBundle("PARAM_LIST", Bundle().apply { params.forEach { (k, v) -> putString(k, v) } })
    }
}
