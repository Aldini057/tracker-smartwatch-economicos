package com.tracker.smartwatch

import android.Manifest
import android.content.Intent
import android.content.SharedPreferences
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText

class MainActivity : AppCompatActivity() {

    private lateinit var tvPermissionStatus: TextView
    private lateinit var btnRequestPermission: MaterialButton
    private lateinit var tvMediaStatus: TextView
    private lateinit var etMediaPrompt: TextInputEditText
    private lateinit var btnToggleMedia: MaterialButton
    private lateinit var etSender: TextInputEditText
    private lateinit var etMessage: TextInputEditText
    private lateinit var tvReplyLog: TextView

    private val requestPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
            updatePermissionUi()
            val msg = if (isGranted) {
                "Permiso de notificaciones concedido"
            } else {
                "Permiso denegado. Actívalo en Ajustes para enviar notificaciones."
            }
            Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
        }

    private val prefsListener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        runOnUiThread {
            refreshLog()
            updateMediaUi()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        NotificationHelper.createNotificationChannel(this)

        tvPermissionStatus = findViewById(R.id.tvPermissionStatus)
        btnRequestPermission = findViewById(R.id.btnRequestPermission)
        tvMediaStatus = findViewById(R.id.tvMediaStatus)
        etMediaPrompt = findViewById(R.id.etMediaPrompt)
        btnToggleMedia = findViewById(R.id.btnToggleMedia)
        etSender = findViewById(R.id.etSender)
        etMessage = findViewById(R.id.etMessage)
        tvReplyLog = findViewById(R.id.tvReplyLog)

        btnRequestPermission.setOnClickListener {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                requestPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        btnToggleMedia.setOnClickListener {
            if (MediaControlService.isRunning) {
                stopMediaListener()
            } else {
                startMediaListener()
            }
        }

        findViewById<MaterialButton>(R.id.btnNotifyAndListen).setOnClickListener {
            startMediaListener()
            val prompt = etMediaPrompt.text?.toString().orEmpty()
            val sent = NotificationHelper.sendStandardReplyNotification(
                this,
                etSender.text?.toString().orEmpty(),
                prompt.ifBlank { etMessage.text?.toString().orEmpty() }
            )
            if (sent) {
                Toast.makeText(this, "Aviso enviado y escucha activa. Abre Música en tu reloj.", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(this, "Escucha activa (concede permiso de notificaciones para vibrar el reloj).", Toast.LENGTH_SHORT).show()
            }
        }

        findViewById<MaterialButton>(R.id.btnSendMessaging).setOnClickListener {
            val sent = NotificationHelper.sendMessagingReplyNotification(
                this,
                etSender.text?.toString().orEmpty(),
                etMessage.text?.toString().orEmpty()
            )
            if (sent) {
                Toast.makeText(this, "Notificación (Chat) enviada.", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(this, "Primero concede el permiso de notificaciones.", Toast.LENGTH_SHORT).show()
            }
        }

        findViewById<MaterialButton>(R.id.btnSendStandard).setOnClickListener {
            val sent = NotificationHelper.sendStandardReplyNotification(
                this,
                etSender.text?.toString().orEmpty(),
                etMessage.text?.toString().orEmpty()
            )
            if (sent) {
                Toast.makeText(this, "Notificación (Estándar) enviada.", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(this, "Primero concede el permiso de notificaciones.", Toast.LENGTH_SHORT).show()
            }
        }

        findViewById<MaterialButton>(R.id.btnClearLog).setOnClickListener {
            ReplyStore.clear(this)
            refreshLog()
        }

        updatePermissionUi()
        updateMediaUi()
        refreshLog()
    }

    override fun onResume() {
        super.onResume()
        ReplyStore.getPrefs(this).registerOnSharedPreferenceChangeListener(prefsListener)
        updatePermissionUi()
        updateMediaUi()
        refreshLog()
    }

    override fun onPause() {
        super.onPause()
        ReplyStore.getPrefs(this).unregisterOnSharedPreferenceChangeListener(prefsListener)
    }

    private fun startMediaListener() {
        val prompt = etMediaPrompt.text?.toString().orEmpty()
        val intent = Intent(this, MediaControlService::class.java).apply {
            action = MediaControlService.ACTION_START
            putExtra(MediaControlService.EXTRA_PROMPT, prompt)
        }
        ContextCompat.startForegroundService(this, intent)
        tvMediaStatus.text = "Estado: ESCUCHANDO (abre Música en tu reloj)"
        btnToggleMedia.text = "Detener escucha de reloj"
    }

    private fun stopMediaListener() {
        val intent = Intent(this, MediaControlService::class.java).apply {
            action = MediaControlService.ACTION_STOP
        }
        startService(intent)
        tvMediaStatus.text = "Estado: DETENIDO"
        btnToggleMedia.text = "Activar escucha de reloj (MediaSession)"
    }

    private fun updateMediaUi() {
        if (MediaControlService.isRunning) {
            tvMediaStatus.text = "Estado: ESCUCHANDO (abre Música en tu reloj)"
            btnToggleMedia.text = "Detener escucha de reloj"
        } else {
            tvMediaStatus.text = "Estado: DETENIDO"
            btnToggleMedia.text = "Activar escucha de reloj (MediaSession)"
        }
    }

    private fun updatePermissionUi() {
        val granted = NotificationHelper.hasNotificationPermission(this)
        if (granted) {
            tvPermissionStatus.text = "Permiso de notificaciones: ACTIVO"
            btnRequestPermission.visibility = View.GONE
        } else {
            tvPermissionStatus.text = "Permiso de notificaciones: PENDIENTE"
            btnRequestPermission.visibility = View.VISIBLE
        }
    }

    private fun refreshLog() {
        val log = ReplyStore.getLog(this)
        tvReplyLog.text = if (log.isBlank()) {
            "Aún no se han recibido eventos.\nActiva la escucha y presiona ⏯, ⏭ o ⏮ en tu reloj."
        } else {
            log
        }
    }
}
