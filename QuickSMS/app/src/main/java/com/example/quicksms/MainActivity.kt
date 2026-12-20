package com.example.quicksms

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class SmsPreset(
    val id: String,
    val name: String,
    val phone: String,
    val message: String
)

class MainActivity : AppCompatActivity() {

    private lateinit var tvNoPresets: TextView
    private lateinit var presetsContainer: LinearLayout
    private lateinit var etContactName: TextInputEditText
    private lateinit var etPhoneNumber: TextInputEditText
    private lateinit var etMessageText: TextInputEditText

    private val prefs by lazy {
        getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        tvNoPresets = findViewById(R.id.tvNoPresets)
        presetsContainer = findViewById(R.id.presetsContainer)
        etContactName = findViewById(R.id.etContactName)
        etPhoneNumber = findViewById(R.id.etPhoneNumber)
        etMessageText = findViewById(R.id.etMessageText)

        findViewById<MaterialButton>(R.id.btnSavePreset).setOnClickListener {
            saveNewPreset()
        }

        renderPresets()
    }

    private fun saveNewPreset() {
        val name = etContactName.text?.toString()?.trim().orEmpty()
        val rawPhone = etPhoneNumber.text?.toString()?.trim().orEmpty()
        val sanitizedPhone = buildString {
            rawPhone.forEachIndexed { idx, ch ->
                if (ch.isDigit() || (idx == 0 && ch == '+')) append(ch)
            }
        }
        val message = etMessageText.text?.toString()?.trim().orEmpty()

        if (sanitizedPhone.count { it.isDigit() } < 5) {
            Toast.makeText(this, "Enter a valid mobile number", Toast.LENGTH_SHORT).show()
            return
        }
        if (message.isBlank()) {
            Toast.makeText(this, "Enter a message to save", Toast.LENGTH_SHORT).show()
            return
        }

        val list = loadPresets().toMutableList()
        list.add(
            0,
            SmsPreset(
                id = UUID.randomUUID().toString(),
                name = name,
                phone = sanitizedPhone,
                message = message
            )
        )
        persistPresets(list)

        etContactName.setText("")
        etPhoneNumber.setText("")
        etMessageText.setText("")
        renderPresets()
        Toast.makeText(this, "Saved quick SMS button", Toast.LENGTH_SHORT).show()
    }

    private fun openSmsApp(preset: SmsPreset) {
        val intent = Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.parse("smsto:${preset.phone}")
            putExtra("sms_body", preset.message)
        }
        try {
            startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(this, "No SMS app found on this device", Toast.LENGTH_SHORT).show()
        }
    }

    private fun renderPresets() {
        val presets = loadPresets()
        presetsContainer.removeAllViews()
        tvNoPresets.visibility = if (presets.isEmpty()) View.VISIBLE else View.GONE

        val inflater = LayoutInflater.from(this)
        presets.forEach { preset ->
            val card = inflater.inflate(R.layout.item_sms_preset, presetsContainer, false)
            val tvTitle = card.findViewById<TextView>(R.id.tvPresetTitle)
            val tvMessage = card.findViewById<TextView>(R.id.tvPresetMessage)
            val tapArea = card.findViewById<View>(R.id.presetTapArea)
            val btnOpenSms = card.findViewById<MaterialButton>(R.id.btnOpenSms)
            val btnDelete = card.findViewById<ImageButton>(R.id.btnDeletePreset)

            tvTitle.text = if (preset.name.isNotBlank()) {
                "${preset.name} (${preset.phone})"
            } else {
                preset.phone
            }
            tvMessage.text = preset.message

            tapArea.setOnClickListener { openSmsApp(preset) }
            btnOpenSms.setOnClickListener { openSmsApp(preset) }
            btnDelete.setOnClickListener {
                val updated = loadPresets().filterNot { it.id == preset.id }
                persistPresets(updated)
                renderPresets()
            }

            presetsContainer.addView(card)
        }
    }

    private fun loadPresets(): List<SmsPreset> {
        val raw = prefs.getString(KEY_PRESETS, "[]").orEmpty()
        val array = runCatching { JSONArray(raw) }.getOrElse { JSONArray() }
        val result = mutableListOf<SmsPreset>()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val phone = obj.optString("phone").trim()
            val message = obj.optString("message").trim()
            if (phone.isNotBlank() && message.isNotBlank()) {
                result.add(
                    SmsPreset(
                        id = obj.optString("id").ifBlank { i.toString() },
                        name = obj.optString("name").trim(),
                        phone = phone,
                        message = message
                    )
                )
            }
        }
        return result
    }

    private fun persistPresets(list: List<SmsPreset>) {
        val array = JSONArray()
        list.forEach { preset ->
            array.put(
                JSONObject().apply {
                    put("id", preset.id)
                    put("name", preset.name)
                    put("phone", preset.phone)
                    put("message", preset.message)
                }
            )
        }
        prefs.edit().putString(KEY_PRESETS, array.toString()).apply()
    }

    companion object {
        private const val PREFS_NAME = "quick_sms_prefs"
        private const val KEY_PRESETS = "sms_presets_json"
    }
}
