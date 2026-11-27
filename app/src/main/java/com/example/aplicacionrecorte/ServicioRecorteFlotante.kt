package com.example.aplicacionrecorte

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.IBinder
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import androidx.core.app.NotificationCompat

class ServicioRecorteFlotante : Service() {

    private lateinit var windowManager: WindowManager
    private var vistaFlotante: View? = null

    companion object {
        var imagenRecortada: Bitmap? = null
        var posX: Int = -1
        var posY: Int = 120
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        iniciarNotificacionPrimerPlano()
        mostrarRecorteFlotante()
    }

    private fun iniciarNotificacionPrimerPlano() {
        val channelId = "canal_recorte_flotante"
        val channel = NotificationChannel(
            channelId,
            "Recorte Fijado",
            NotificationManager.IMPORTANCE_LOW
        )
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(channel)

        val notification: Notification = NotificationCompat.Builder(this, channelId)
            .setContentTitle("Recorte fijado en pantalla")
            .setContentText("Arrastra para mover o toca X para cerrar")
            .setSmallIcon(android.R.drawable.ic_menu_crop)
            .build()

        startForeground(1001, notification)
    }

    private fun mostrarRecorteFlotante() {
        val contenedor = FrameLayout(this).apply {
            setBackgroundColor(Color.DKGRAY)
            setPadding(6, 6, 6, 6)
        }

        val imageView = ImageView(this).apply {
            if (imagenRecortada != null) {
                setImageBitmap(imagenRecortada)
            } else {
                // Cuadro azul de prueba
                setBackgroundColor(Color.parseColor("#1E88E5"))
                minimumWidth = 500
                minimumHeight = 200
            }
        }

        val botonCerrar = ImageButton(this).apply {
            setImageResource(android.R.drawable.ic_menu_close_clear_cancel)
            setBackgroundColor(Color.parseColor("#AA000000"))
            setOnClickListener {
                stopSelf()
            }
        }

        val paramsCerrar = FrameLayout.LayoutParams(80, 80).apply {
            gravity = Gravity.TOP or Gravity.END
        }

        contenedor.addView(imageView)
        contenedor.addView(botonCerrar, paramsCerrar)

        val anchoPantalla = resources.displayMetrics.widthPixels
        val anchoRecorte = imagenRecortada?.width ?: 500

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = if (posX >= 0) posX else (anchoPantalla - anchoRecorte - 32).coerceAtLeast(16)
            y = posY
        }


        contenedor.setOnTouchListener(object : View.OnTouchListener {
            private var initialX = 0
            private var initialY = 0
            private var initialTouchX = 0f
            private var initialTouchY = 0f

            override fun onTouch(v: View?, event: MotionEvent): Boolean {
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        initialX = params.x
                        initialY = params.y
                        initialTouchX = event.rawX
                        initialTouchY = event.rawY
                        return true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        params.x = initialX + (event.rawX - initialTouchX).toInt()
                        params.y = initialY + (event.rawY - initialTouchY).toInt()
                        windowManager.updateViewLayout(contenedor, params)
                        return true
                    }
                }
                return false
            }
        })

        vistaFlotante = contenedor
        windowManager.addView(contenedor, params)
    }

    override fun onDestroy() {
        super.onDestroy()
        vistaFlotante?.let { windowManager.removeView(it) }
        imagenRecortada = null
    }
}
