package com.example.quickwhatsapp

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.core.content.IntentCompat

class ShareForwardActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val number = PrefsStore.getActivePhone(this)
        val imageUri = if (intent?.action == Intent.ACTION_SEND &&
            intent.type?.startsWith("image/") == true
        ) {
            IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
        } else {
            null
        }

        if (number.isBlank()) {
            Toast.makeText(this, "Save a default WhatsApp number in the app first", Toast.LENGTH_SHORT).show()
            startActivity(Intent(this, MainActivity::class.java))
            finish()
            return
        }

        if (imageUri != null) {
            PrefsStore.openWhatsAppShare(this, imageUri, intent.type)
        }

        finish()
    }
}
