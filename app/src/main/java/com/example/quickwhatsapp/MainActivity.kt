package com.example.quickwhatsapp

import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import com.google.android.material.button.MaterialButton
import com.google.android.material.button.MaterialButtonToggleGroup
import com.google.android.material.textfield.TextInputEditText
import java.io.File

class MainActivity : AppCompatActivity() {

    private lateinit var tvActiveRecipient: TextView
    private lateinit var tvNoContacts: TextView
    private lateinit var contactsContainer: LinearLayout
    private lateinit var etContactName: TextInputEditText
    private lateinit var etPhoneNumber: TextInputEditText
    private lateinit var etDefaultCaption: TextInputEditText
    private lateinit var toggleWhatsAppApp: MaterialButtonToggleGroup

    private var pendingCameraUri: Uri? = null

    private val pickImage = registerForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            PrefsStore.openWhatsAppShare(this, uri)
        }
    }

    private val takePicture = registerForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success: Boolean ->
        val uri = pendingCameraUri
        if (success && uri != null) {
            PrefsStore.openWhatsAppShare(this, uri, "image/jpeg")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        tvActiveRecipient = findViewById(R.id.tvActiveRecipient)
        tvNoContacts = findViewById(R.id.tvNoContacts)
        contactsContainer = findViewById(R.id.contactsContainer)
        etContactName = findViewById(R.id.etContactName)
        etPhoneNumber = findViewById(R.id.etPhoneNumber)
        etDefaultCaption = findViewById(R.id.etDefaultCaption)
        toggleWhatsAppApp = findViewById(R.id.toggleWhatsAppApp)

        val btnSaveNumber = findViewById<MaterialButton>(R.id.btnSaveNumber)
        val btnPickAndShare = findViewById<MaterialButton>(R.id.btnPickAndShare)
        val btnTakePhoto = findViewById<MaterialButton>(R.id.btnTakePhoto)
        val btnSaveSettings = findViewById<MaterialButton>(R.id.btnSaveSettings)

        etDefaultCaption.setText(PrefsStore.getCaption(this))
        val initialPkg = PrefsStore.getWhatsAppPackage(this)
        toggleWhatsAppApp.check(
            if (initialPkg == PrefsStore.PKG_WHATSAPP_BUSINESS) {
                R.id.btnAppBusiness
            } else {
                R.id.btnAppStandard
            }
        )

        btnSaveNumber.setOnClickListener {
            val saved = PrefsStore.saveContact(
                this,
                etContactName.text?.toString().orEmpty(),
                etPhoneNumber.text?.toString().orEmpty()
            )
            if (saved == null) {
                Toast.makeText(
                    this,
                    "Enter country code + phone number (at least 8 digits)",
                    Toast.LENGTH_SHORT
                ).show()
                return@setOnClickListener
            }
            etContactName.setText("")
            etPhoneNumber.setText("")
            refreshContactsUI()
            Toast.makeText(this, "Saved & selected ${saved.phone}", Toast.LENGTH_SHORT).show()
        }

        btnPickAndShare.setOnClickListener {
            if (PrefsStore.getActivePhone(this).isBlank()) {
                Toast.makeText(this, "Save a recipient number first", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            pickImage.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        }

        btnTakePhoto.setOnClickListener {
            if (PrefsStore.getActivePhone(this).isBlank()) {
                Toast.makeText(this, "Save a recipient number first", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val photoFile = File(cacheDir, "quick_photo_${System.currentTimeMillis()}.jpg")
            val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", photoFile)
            pendingCameraUri = uri
            takePicture.launch(uri)
        }

        btnSaveSettings.setOnClickListener {
            val selectedPkg = if (toggleWhatsAppApp.checkedButtonId == R.id.btnAppBusiness) {
                PrefsStore.PKG_WHATSAPP_BUSINESS
            } else {
                PrefsStore.PKG_WHATSAPP
            }
            PrefsStore.setWhatsAppPackage(this, selectedPkg)
            PrefsStore.setCaption(this, etDefaultCaption.text?.toString().orEmpty())
            Toast.makeText(this, "Settings saved", Toast.LENGTH_SHORT).show()
        }

        refreshContactsUI()
    }

    private fun refreshContactsUI() {
        val activePhone = PrefsStore.getActivePhone(this)
        val activeName = PrefsStore.getActiveName(this)
        tvActiveRecipient.text = when {
            activePhone.isBlank() -> "No recipient saved yet"
            activeName.isNotBlank() -> "$activeName (+$activePhone)"
            else -> "+$activePhone"
        }

        val contacts = PrefsStore.getContacts(this)
        contactsContainer.removeAllViews()
        tvNoContacts.visibility = if (contacts.isEmpty()) View.VISIBLE else View.GONE

        val inflater = LayoutInflater.from(this)
        contacts.forEach { contact ->
            val row = inflater.inflate(R.layout.item_contact, contactsContainer, false)
            val tvName = row.findViewById<TextView>(R.id.tvItemName)
            val tvPhone = row.findViewById<TextView>(R.id.tvItemPhone)
            val tvBadge = row.findViewById<TextView>(R.id.tvActiveBadge)
            val btnDelete = row.findViewById<ImageButton>(R.id.btnDeleteContact)

            tvName.text = contact.name.ifBlank { "+${contact.phone}" }
            tvPhone.text = "+${contact.phone}"
            tvBadge.visibility = if (contact.phone == activePhone) View.VISIBLE else View.GONE

            row.setOnClickListener {
                PrefsStore.setActiveContact(this, contact)
                refreshContactsUI()
                Toast.makeText(
                    this,
                    "Active recipient: ${contact.name.ifBlank { contact.phone }}",
                    Toast.LENGTH_SHORT
                ).show()
            }

            btnDelete.setOnClickListener {
                PrefsStore.deleteContact(this, contact.phone)
                refreshContactsUI()
            }

            contactsContainer.addView(row)
        }
    }
}
