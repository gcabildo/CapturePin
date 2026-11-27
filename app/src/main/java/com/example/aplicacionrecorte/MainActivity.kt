package com.example.aplicacionrecorte

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat

class MainActivity : ComponentActivity() {

    private val permisoSuperposicionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        if (Settings.canDrawOverlays(this)) {
            verificarServicioAccesibilidad()
        } else {
            Toast.makeText(this, "Activa el permiso para mostrar sobre otras apps", Toast.LENGTH_LONG).show()
            finish()
        }
    }

    private val permisoNotificacionesLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        verificarPermisoSuperposicion()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        overrideActivityTransition(OVERRIDE_TRANSITION_OPEN, 0, 0)
        overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0)

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            permisoNotificacionesLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            verificarPermisoSuperposicion()
        }
    }

    private fun verificarPermisoSuperposicion() {
        if (!Settings.canDrawOverlays(this)) {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName")
            )
            permisoSuperposicionLauncher.launch(intent)
        } else {
            verificarServicioAccesibilidad()
        }
    }

    private fun verificarServicioAccesibilidad() {
        val servicio = ServicioAccesibilidadCaptura.instancia
        if (servicio == null) {
            Toast.makeText(
                this,
                "Activa 'AplicacionRecorte' en Accesibilidad para capturas sin diálogo",
                Toast.LENGTH_LONG
            ).show()
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            finish()
        } else {
            // Cerramos esta Activity transparente y esperamos 300ms para que desaparezca
            // por completo antes de tomar el pantallazo limpio
            finish()
            overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0)
            Handler(Looper.getMainLooper()).postDelayed({
                servicio.tomarCapturaInstantanea()
            }, 500)
        }
    }
}
