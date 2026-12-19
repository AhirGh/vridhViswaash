package app.saathi.elder.sos

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.core.content.ContextCompat
import app.saathi.elder.data.Contact
import app.saathi.elder.data.SaathiApi

object Sos {
    /** Starts a phone call (direct if CALL_PHONE is granted, otherwise opens the dialer). */
    fun dial(context: Context, phone: String) {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED
        val intent = Intent(if (granted) Intent.ACTION_CALL else Intent.ACTION_DIAL, Uri.parse("tel:$phone"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    /**
     * Raises SOS. The call to the first contact is placed no matter what the server says:
     * SOS must never depend on the network or the AI. Returns false if the server could not be told.
     */
    suspend fun fire(context: Context, api: SaathiApi, contacts: List<Contact>): Boolean {
        val first = contacts.minByOrNull { it.notifyOrder }
        val told = runCatching { api.sos("SOS button held") }.isSuccess
        if (first != null) dial(context, first.phone)
        return told
    }
}
