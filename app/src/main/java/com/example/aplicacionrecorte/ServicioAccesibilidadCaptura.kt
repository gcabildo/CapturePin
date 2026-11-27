package com.example.aplicacionrecorte

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.graphics.Bitmap
import android.view.Display
import android.view.accessibility.AccessibilityEvent
import android.widget.Toast
import java.util.concurrent.Executors

class ServicioAccesibilidadCaptura : AccessibilityService() {

    companion object {
        var instancia: ServicioAccesibilidadCaptura? = null
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instancia = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}

    override fun onDestroy() {
        super.onDestroy()
        instancia = null
    }

    fun tomarCapturaInstantanea() {
        takeScreenshot(
            Display.DEFAULT_DISPLAY,
            Executors.newSingleThreadExecutor(),
            object : TakeScreenshotCallback {
                override fun onSuccess(screenshot: ScreenshotResult) {
                    val hardwareBuffer = screenshot.hardwareBuffer
                    val colorSpace = screenshot.colorSpace
                    val bitmapHardware = Bitmap.wrapHardwareBuffer(hardwareBuffer, colorSpace)

                    // Convertimos a ARGB_8888 mutable para poder recortarlo sin problemas
                    val bitmapCopia = bitmapHardware?.copy(Bitmap.Config.ARGB_8888, false)
                    hardwareBuffer.close()

                    if (bitmapCopia != null) {
                        ActividadRecorte.capturaCompleta = bitmapCopia
                        val intent = Intent(this@ServicioAccesibilidadCaptura, ActividadRecorte::class.java).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        startActivity(intent)
                    }
                }

                override fun onFailure(errorCode: Int) {
                    mainExecutor.execute {
                        Toast.makeText(this@ServicioAccesibilidadCaptura, "Error al capturar: $errorCode", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        )
    }
}
