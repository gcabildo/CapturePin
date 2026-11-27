package com.example.aplicacionrecorte

import android.accessibilityservice.AccessibilityService
import android.graphics.Bitmap
import android.graphics.ColorSpace
import android.os.Handler
import android.os.Looper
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
        try {
            takeScreenshot(
                Display.DEFAULT_DISPLAY,
                Executors.newSingleThreadExecutor(),
                object : TakeScreenshotCallback {
                    override fun onSuccess(screenshot: ScreenshotResult) {
                        try {
                            val hardwareBuffer = screenshot.hardwareBuffer
                            val colorSpace = screenshot.colorSpace ?: ColorSpace.get(ColorSpace.Named.SRGB)
                            val bitmapHardware = Bitmap.wrapHardwareBuffer(hardwareBuffer, colorSpace)
                            val bitmapCopia = bitmapHardware?.copy(Bitmap.Config.ARGB_8888, false)
                            hardwareBuffer.close()

                            if (bitmapCopia != null) {
                                Handler(Looper.getMainLooper()).post {
                                    EditorRecorteOverlay(
                                        this@ServicioAccesibilidadCaptura,
                                        bitmapCopia
                                    ).mostrar()
                                }
                            } else {
                                mostrarAviso("No se pudo procesar el bitmap de la captura")
                            }
                        } catch (e: Exception) {
                            mostrarAviso("Error procesando imagen: ${e.message}")
                        }
                    }

                    override fun onFailure(errorCode: Int) {
                        mostrarAviso("Fallo takeScreenshot, código: $errorCode")
                    }
                }
            )
        } catch (e: Exception) {
            mostrarAviso("Error al invocar captura: ${e.message}")
        }
    }

    private fun mostrarAviso(mensaje: String) {
        Handler(Looper.getMainLooper()).post {
            Toast.makeText(this, mensaje, Toast.LENGTH_LONG).show()
        }
    }
}
