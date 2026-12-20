package com.example.pillreminder

import android.Manifest
import android.app.TimePickerDialog
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText

class MainActivity : AppCompatActivity() {

    private lateinit var tvTodaySummary: TextView
    private lateinit var tvTodayDate: TextView
    private lateinit var tvNoMedicines: TextView
    private lateinit var medicinesContainer: LinearLayout
    private lateinit var etMedName: TextInputEditText
    private lateinit var etMedDosage: TextInputEditText
    private lateinit var btnPickTime: MaterialButton

    private var selectedHour = 8
    private var selectedMinute = 0

    private val requestNotificationPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) {
            Toast.makeText(
                this,
                "Notification permission denied — reminders won't pop up",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        ReminderStore.ensureChannel(this)
        askNotificationPermissionIfNeeded()

        tvTodaySummary = findViewById(R.id.tvTodaySummary)
        tvTodayDate = findViewById(R.id.tvTodayDate)
        tvNoMedicines = findViewById(R.id.tvNoMedicines)
        medicinesContainer = findViewById(R.id.medicinesContainer)
        etMedName = findViewById(R.id.etMedName)
        etMedDosage = findViewById(R.id.etMedDosage)
        btnPickTime = findViewById(R.id.btnPickTime)

        updateTimeButtonLabel()

        btnPickTime.setOnClickListener {
            TimePickerDialog(
                this,
                { _, hourOfDay, minute ->
                    selectedHour = hourOfDay
                    selectedMinute = minute
                    updateTimeButtonLabel()
                },
                selectedHour,
                selectedMinute,
                false
            ).show()
        }

        findViewById<MaterialButton>(R.id.btnAddMedicine).setOnClickListener {
            val name = etMedName.text?.toString()?.trim().orEmpty()
            val dosage = etMedDosage.text?.toString()?.trim().orEmpty()
            if (name.isBlank()) {
                Toast.makeText(this, "Enter medicine name", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            ReminderStore.addMedicine(this, name, dosage, selectedHour, selectedMinute)
            etMedName.setText("")
            etMedDosage.setText("")
            renderMedicines()
            Toast.makeText(this, "Saved reminder for $name", Toast.LENGTH_SHORT).show()
        }

        renderMedicines()
    }

    override fun onResume() {
        super.onResume()
        renderMedicines()
    }

    private fun updateTimeButtonLabel() {
        btnPickTime.text = "Reminder Time: ${ReminderStore.formatTime(selectedHour, selectedMinute)}"
    }

    private fun askNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            requestNotificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    private fun renderMedicines() {
        val meds = ReminderStore.getMedicines(this)
        val takenCount = meds.count { ReminderStore.getTakenTimeToday(this, it.id) != null }

        tvTodaySummary.text = "Today: $takenCount / ${meds.size} taken"
        tvTodayDate.text = ReminderStore.todayDisplay()

        medicinesContainer.removeAllViews()
        tvNoMedicines.visibility = if (meds.isEmpty()) View.VISIBLE else View.GONE

        val inflater = LayoutInflater.from(this)
        meds.forEach { med ->
            val card = inflater.inflate(R.layout.item_medicine, medicinesContainer, false)
            val tvName = card.findViewById<TextView>(R.id.tvMedName)
            val tvMeta = card.findViewById<TextView>(R.id.tvMedMeta)
            val tvStatus = card.findViewById<TextView>(R.id.tvMedStatus)
            val btnMarkTaken = card.findViewById<MaterialButton>(R.id.btnMarkTaken)
            val btnDelete = card.findViewById<ImageButton>(R.id.btnDeleteMed)

            tvName.text = med.name
            val timeStr = ReminderStore.formatTime(med.hour, med.minute)
            tvMeta.text = if (med.dosage.isNotBlank()) "$timeStr • ${med.dosage}" else timeStr

            val takenAt = ReminderStore.getTakenTimeToday(this, med.id)
            if (takenAt != null) {
                tvStatus.text = "✓ Taken today at $takenAt"
                tvStatus.setTextColor(0xFF2E7D32.toInt())
                btnMarkTaken.text = "Taken ✓ (Tap to Undo)"
                btnMarkTaken.alpha = 0.75f
            } else {
                tvStatus.text = "Pending for today"
                tvStatus.setTextColor(0xFFC62828.toInt())
                btnMarkTaken.text = "Mark as Taken"
                btnMarkTaken.alpha = 1.0f
            }

            btnMarkTaken.setOnClickListener {
                ReminderStore.toggleTakenToday(this, med.id)
                renderMedicines()
            }

            btnDelete.setOnClickListener {
                ReminderStore.deleteMedicine(this, med.id)
                renderMedicines()
            }

            medicinesContainer.addView(card)
        }
    }
}
