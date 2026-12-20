package com.example.quickwhatsapp

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import org.json.JSONArray
import org.json.JSONObject

data class SavedContact(
    val name: String,
    val phone: String
)

object PrefsStore {
    private const val PREFS_NAME = "quick_share_prefs"
    private const val KEY_PHONE = "default_phone"
    private const val KEY_NAME = "default_name"
    private const val KEY_CONTACTS = "saved_contacts_json"
    private const val KEY_CAPTION = "default_caption"
    private const val KEY_PACKAGE = "whatsapp_package"

    const val PKG_WHATSAPP = "com.whatsapp"
    const val PKG_WHATSAPP_BUSINESS = "com.whatsapp.w4b"

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getActivePhone(context: Context): String =
        prefs(context).getString(KEY_PHONE, "").orEmpty()

    fun getActiveName(context: Context): String =
        prefs(context).getString(KEY_NAME, "").orEmpty()

    fun setActiveContact(context: Context, contact: SavedContact) {
        prefs(context).edit()
            .putString(KEY_PHONE, contact.phone)
            .putString(KEY_NAME, contact.name)
            .apply()
    }

    fun getContacts(context: Context): List<SavedContact> {
        val raw = prefs(context).getString(KEY_CONTACTS, "[]").orEmpty()
        val array = runCatching { JSONArray(raw) }.getOrElse { JSONArray() }
        val result = mutableListOf<SavedContact>()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val phone = obj.optString("phone").trim()
            val name = obj.optString("name").trim()
            if (phone.isNotBlank()) {
                result.add(SavedContact(name = name, phone = phone))
            }
        }
        return result
    }

    fun saveContact(context: Context, name: String, rawPhone: String): SavedContact? {
        val digits = rawPhone.filter { it.isDigit() }
        if (digits.length < 8) return null

        val cleanName = name.trim()
        val existing = getContacts(context).toMutableList()
        val idx = existing.indexOfFirst { it.phone == digits }
        val entry = SavedContact(name = cleanName, phone = digits)
        if (idx >= 0) {
            existing[idx] = entry
        } else {
            existing.add(0, entry)
        }

        persistContacts(context, existing)
        setActiveContact(context, entry)
        return entry
    }

    fun deleteContact(context: Context, phone: String) {
        val updated = getContacts(context).filterNot { it.phone == phone }
        persistContacts(context, updated)
        if (getActivePhone(context) == phone) {
            val next = updated.firstOrNull()
            if (next != null) {
                setActiveContact(context, next)
            } else {
                prefs(context).edit().remove(KEY_PHONE).remove(KEY_NAME).apply()
            }
        }
    }

    private fun persistContacts(context: Context, contacts: List<SavedContact>) {
        val array = JSONArray()
        contacts.forEach { contact ->
            array.put(
                JSONObject().apply {
                    put("name", contact.name)
                    put("phone", contact.phone)
                }
            )
        }
        prefs(context).edit().putString(KEY_CONTACTS, array.toString()).apply()
    }

    fun getCaption(context: Context): String =
        prefs(context).getString(KEY_CAPTION, "").orEmpty()

    fun setCaption(context: Context, caption: String) {
        prefs(context).edit().putString(KEY_CAPTION, caption.trim()).apply()
    }

    fun getWhatsAppPackage(context: Context): String =
        prefs(context).getString(KEY_PACKAGE, PKG_WHATSAPP) ?: PKG_WHATSAPP

    fun setWhatsAppPackage(context: Context, pkg: String) {
        prefs(context).edit().putString(KEY_PACKAGE, pkg).apply()
    }

    fun openWhatsAppShare(context: Context, imageUri: Uri, mimeType: String? = null) {
        val number = getActivePhone(context)
        if (number.isBlank()) {
            Toast.makeText(context, "Save a recipient number first", Toast.LENGTH_SHORT).show()
            return
        }

        val targetPackage = getWhatsAppPackage(context)
        val caption = getCaption(context)

        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType ?: context.contentResolver.getType(imageUri) ?: "image/*"
            putExtra(Intent.EXTRA_STREAM, imageUri)
            putExtra("jid", "$number@s.whatsapp.net")
            if (caption.isNotBlank()) {
                putExtra(Intent.EXTRA_TEXT, caption)
            }
            setPackage(targetPackage)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        try {
            context.startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            val appLabel = if (targetPackage == PKG_WHATSAPP_BUSINESS) "WhatsApp Business" else "WhatsApp"
            Toast.makeText(context, "$appLabel is not installed", Toast.LENGTH_SHORT).show()
        }
    }
}
