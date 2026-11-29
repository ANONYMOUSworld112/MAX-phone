package com.example.platform

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import androidx.core.content.ContextCompat
import androidx.core.net.toUri

data class ContactCandidate(
    val id: String,
    val displayName: String,
    val phoneNumber: String,
    val label: String
)

/**
 * Contacts lookup & native dialer handoff (FR-013, FR-014).
 * Uses Intent.ACTION_DIAL strictly (never CALL_PHONE) so Android's dialer confirms every call.
 */
class ContactsDialerAdapter(private val context: Context) {

    fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) ==
            PackageManager.PERMISSION_GRANTED

    fun searchContacts(query: String, limit: Int = 15): List<ContactCandidate> {
        if (!hasPermission()) return emptyList()
        val trimmed = query.trim()
        val results = linkedMapOf<String, ContactCandidate>()

        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone._ID,
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER,
            ContactsContract.CommonDataKinds.Phone.TYPE
        )
        val selection = if (trimmed.isNotBlank()) {
            "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ? OR ${ContactsContract.CommonDataKinds.Phone.NUMBER} LIKE ?"
        } else null
        val selectionArgs = if (trimmed.isNotBlank()) arrayOf("%$trimmed%", "%$trimmed%") else null

        runCatching {
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                selection,
                selectionArgs,
                "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC"
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone._ID)
                val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                val typeIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.TYPE)

                while (cursor.moveToNext() && results.size < limit) {
                    val id = if (idIdx >= 0) cursor.getString(idIdx).orEmpty() else ""
                    val name = if (nameIdx >= 0) cursor.getString(nameIdx).orEmpty() else ""
                    val number = if (numIdx >= 0) cursor.getString(numIdx).orEmpty().trim() else ""
                    val type = if (typeIdx >= 0) cursor.getInt(typeIdx) else ContactsContract.CommonDataKinds.Phone.TYPE_MOBILE
                    val label = ContactsContract.CommonDataKinds.Phone.getTypeLabel(context.resources, type, "Mobile").toString()

                    val dedupKey = "${name.lowercase()}|${number.filter { it.isDigit() || it == '+' }}"
                    if (name.isNotBlank() && number.isNotBlank() && !results.containsKey(dedupKey)) {
                        results[dedupKey] = ContactCandidate(id, name, number, label)
                    }
                }
            }
        }
        return results.values.toList()
    }

    fun openDialer(phoneNumber: String): Boolean {
        val cleaned = phoneNumber.trim()
        if (cleaned.isBlank()) return false
        val intent = Intent(Intent.ACTION_DIAL).apply {
            data = "tel:${Uri.encode(cleaned)}".toUri()
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }
}
