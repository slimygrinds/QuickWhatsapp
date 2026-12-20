package com.example.quickwhatsapp

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.Toast
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private val prefs by lazy {
        getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
    }

    private val pickImage = registerForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            sharePhotoToWhatsApp(uri)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val etPhone = findViewById<EditText>(R.id.etPhoneNumber)
        val btnSave = findViewById<Button>(R.id.btnSaveNumber)
        val btnPick = findViewById<Button>(R.id.btnPickAndShare)

        etPhone.setText(prefs.getString(KEY_PHONE, ""))

        btnSave.setOnClickListener {
            val digits = etPhone.text.toString().filter { it.isDigit() }
            if (digits.length < 8) {
                Toast.makeText(this, "Enter country code and phone number", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            prefs.edit().putString(KEY_PHONE, digits).apply()
            etPhone.setText(digits)
            Toast.makeText(this, "Saved $digits", Toast.LENGTH_SHORT).show()
        }

        btnPick.setOnClickListener {
            val saved = prefs.getString(KEY_PHONE, "").orEmpty()
            if (saved.isBlank()) {
                Toast.makeText(this, "Save a recipient number first", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            pickImage.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        }
    }

    private fun sharePhotoToWhatsApp(imageUri: Uri) {
        val number = prefs.getString(KEY_PHONE, "").orEmpty()
        if (number.isBlank()) return

        val intent = Intent(Intent.ACTION_SEND).apply {
            type = contentResolver.getType(imageUri) ?: "image/*"
            putExtra(Intent.EXTRA_STREAM, imageUri)
            putExtra("jid", "$number@s.whatsapp.net")
            setPackage("com.whatsapp")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        try {
            startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(this, "WhatsApp is not installed", Toast.LENGTH_SHORT).show()
        }
    }

    companion object {
        const val PREFS_NAME = "quick_share_prefs"
        const val KEY_PHONE = "default_phone"
    }
}
