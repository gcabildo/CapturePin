package com.srcabildini.ScreenPin

import android.animation.ValueAnimator
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.IBinder
import android.view.GestureDetector
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.animation.AccelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.view.animation.PathInterpolator
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs
import kotlin.math.min

class ServicioRecorteFlotante : Service() {

    private lateinit var windowManager: WindowManager
    private var vistaFlotante: View? = null

    companion object {
        var imagenRecortada: Bitmap? = null
        private var instancia: ServicioRecorteFlotante? = null

        fun desvanecerYRemoverAnterior() {
            instancia?.limpiarVistaConAnimacion()
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        instancia = this
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        iniciarNotificacionPrimerPlano()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val vistaAnterior = vistaFlotante
        if (vistaAnterior != null) {
            vistaAnterior.animate()
                .alpha(0f)
                .setDuration(180L)
                .withEndAction {
                    try {
                        windowManager.removeView(vistaAnterior)
                    } catch (_: Exception) {}
                    if (vistaFlotante === vistaAnterior) {
                        vistaFlotante = null
                    }
                    mostrarRecorteFlotante()
                }
                .start()
        } else {
            mostrarRecorteFlotante()
        }
        return START_NOT_STICKY
    }

    fun limpiarVistaConAnimacion() {
        val vistaAnterior = vistaFlotante ?: return
        vistaFlotante = null
        vistaAnterior.animate()
            .alpha(0f)
            .setDuration(180L)
            .withEndAction {
                try {
                    windowManager.removeView(vistaAnterior)
                } catch (_: Exception) {}
            }
            .start()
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
            .setContentText("Toca el recorte para opciones o doble toque para ampliar")
            .setSmallIcon(android.R.drawable.ic_menu_crop)
            .build()

        startForeground(1001, notification)
    }

    private fun mostrarRecorteFlotante() {
        val bitmapActual = imagenRecortada
        val anchoBase = bitmapActual?.width ?: 500
        val altoBase = bitmapActual?.height ?: 200
        val grosorBorde = 2
        val bordeTotal = grosorBorde * 2

        val anchoPantalla = resources.displayMetrics.widthPixels
        val altoPantalla = resources.displayMetrics.heightPixels

        val maxAnchoPermitido = anchoPantalla * 0.80f - bordeTotal
        val maxAltoPermitido = altoPantalla * 0.50f - bordeTotal
        val escalaMaxima = min(maxAnchoPermitido / anchoBase, maxAltoPermitido / altoBase).coerceAtLeast(1.0f)
        val escalaExpandida = min(1.8f, escalaMaxima)

        var escalaActual = 1.0f
        var expandido = false
        var animatorZoom: ValueAnimator? = null

        val raizVertical = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
        }

        val marcoImagen = FrameLayout(this).apply {
            setBackgroundColor(Color.parseColor("#88444444"))
            setPadding(grosorBorde, grosorBorde, grosorBorde, grosorBorde)
            elevation = 8f
        }

        val imageView = ImageView(this).apply {
            adjustViewBounds = false
            scaleType = ImageView.ScaleType.FIT_XY
            if (bitmapActual != null) {
                setImageBitmap(bitmapActual)
            } else {
                setBackgroundColor(Color.parseColor("#1E88E5"))
            }
        }

        val paramsImageView = FrameLayout.LayoutParams(anchoBase, altoBase)
        marcoImagen.addView(imageView, paramsImageView)

        val paramsMarco = LinearLayout.LayoutParams(
            anchoBase + bordeTotal,
            altoBase + bordeTotal
        )

        val fondoCapsula = GradientDrawable().apply {
            setColor(Color.parseColor("#E6262626"))
            cornerRadius = 60f
        }

        val barraCapsula = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            background = fondoCapsula
            setPadding(20, 8, 20, 8)
            elevation = 12f
            visibility = View.GONE
        }

        fun mostrarCapsulaAnimada() {
            if (barraCapsula.visibility == View.VISIBLE && barraCapsula.alpha == 1f) return
            barraCapsula.animate().cancel()
            barraCapsula.visibility = View.VISIBLE
            barraCapsula.alpha = 0f
            barraCapsula.scaleX = 0.75f
            barraCapsula.scaleY = 0.75f
            barraCapsula.animate()
                .alpha(1f)
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(180L)
                .setInterpolator(OvershootInterpolator(1.2f))
                .start()
        }

        fun ocultarCapsulaAnimada() {
            if (barraCapsula.visibility != View.VISIBLE) return
            barraCapsula.animate().cancel()
            barraCapsula.animate()
                .alpha(0f)
                .scaleX(0.75f)
                .scaleY(0.75f)
                .setDuration(130L)
                .setInterpolator(AccelerateInterpolator())
                .withEndAction {
                    barraCapsula.visibility = View.GONE
                }
                .start()
        }

        val btnCopiar = ImageButton(this).apply {
            setImageResource(R.drawable.ic_copiar)
            contentDescription = "Copiar al portapapeles"
            setBackgroundColor(Color.TRANSPARENT)
            setPadding(28, 16, 28, 16)
            setOnClickListener {
                HapticaUtil.confirmar(this@ServicioRecorteFlotante)
                if (bitmapActual != null) {
                    copiarImagenAlPortapapeles(bitmapActual)
                }
                ocultarCapsulaAnimada()
            }
        }

        val btnCerrar = ImageButton(this).apply {
            setImageResource(R.drawable.ic_cerrar)
            contentDescription = "Cerrar recorte"
            setBackgroundColor(Color.TRANSPARENT)
            setPadding(28, 16, 28, 16)
            setOnClickListener {
                HapticaUtil.tick(this@ServicioRecorteFlotante)
                stopSelf()
            }
        }

        barraCapsula.addView(btnCopiar)
        barraCapsula.addView(btnCerrar)

        val paramsCapsula = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            topMargin = 14
        }

        raizVertical.addView(marcoImagen, paramsMarco)
        raizVertical.addView(barraCapsula, paramsCapsula)

        val margenDerecho = 32
        val destinoYInicial = (altoPantalla * 0.25f).toInt()

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            windowAnimations = 0
            gravity = Gravity.TOP or Gravity.START
            x = (anchoPantalla - (anchoBase + bordeTotal) - margenDerecho).coerceAtLeast(16)
            y = destinoYInicial
        }

        fun alternarDobleToque() {
            if (vistaFlotante == null) return
            animatorZoom?.cancel()
            HapticaUtil.tick(this)

            val escalaInicio = escalaActual
            val escalaDestino = if (expandido) 1.0f else escalaExpandida
            expandido = !expandido

            val inicioX = params.x.toFloat()
            val inicioY = params.y.toFloat()
            val anchoVentanaInicio = (anchoBase * escalaInicio).toInt() + bordeTotal
            val altoVentanaInicio = (altoBase * escalaInicio).toInt() + bordeTotal

            val anchoVentanaDestino = (anchoBase * escalaDestino).toInt() + bordeTotal
            val altoVentanaDestino = (altoBase * escalaDestino).toInt() + bordeTotal

            val centroXInicio = inicioX + anchoVentanaInicio / 2f
            val bordeInferiorInicio = inicioY + altoVentanaInicio
            val destinoX = (centroXInicio - anchoVentanaDestino / 2f)
                .coerceIn(16f, (anchoPantalla - anchoVentanaDestino - 16).coerceAtLeast(16).toFloat())
            val destinoY = (bordeInferiorInicio - altoVentanaDestino)
                .coerceIn(60f, (altoPantalla - altoVentanaDestino - 60).coerceAtLeast(60).toFloat())

            animatorZoom = ValueAnimator.ofFloat(0f, 1f).apply {
                duration = 320L
                interpolator = PathInterpolator(0.22f, 1.0f, 0.36f, 1.0f)
                addUpdateListener { anim ->
                    if (vistaFlotante == null) return@addUpdateListener
                    val t = anim.animatedValue as Float
                    val s = escalaInicio + (escalaDestino - escalaInicio) * t
                    escalaActual = s

                    val nuevoAnchoImg = (anchoBase * s).toInt()
                    val nuevoAltoImg = (altoBase * s).toInt()

                    paramsImageView.width = nuevoAnchoImg
                    paramsImageView.height = nuevoAltoImg
                    imageView.layoutParams = paramsImageView

                    paramsMarco.width = nuevoAnchoImg + bordeTotal
                    paramsMarco.height = nuevoAltoImg + bordeTotal
                    marcoImagen.layoutParams = paramsMarco

                    params.x = (inicioX + (destinoX - inicioX) * t).toInt()
                    params.y = (inicioY + (destinoY - inicioY) * t).toInt()

                    try {
                        windowManager.updateViewLayout(raizVertical, params)
                    } catch (_: Exception) {}
                }
                start()
            }
        }

        val gestureDetector = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                HapticaUtil.click(this@ServicioRecorteFlotante)
                if (barraCapsula.visibility == View.VISIBLE) {
                    ocultarCapsulaAnimada()
                } else {
                    mostrarCapsulaAnimada()
                }
                return true
            }

            override fun onDoubleTap(e: MotionEvent): Boolean {
                ocultarCapsulaAnimada()
                alternarDobleToque()
                return true
            }
        })

        marcoImagen.setOnTouchListener(object : View.OnTouchListener {
            private var initialX = 0
            private var initialY = 0
            private var initialTouchX = 0f
            private var initialTouchY = 0f
            private var seMovio = false

            override fun onTouch(v: View?, event: MotionEvent): Boolean {
                gestureDetector.onTouchEvent(event)

                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        initialX = params.x
                        initialY = params.y
                        initialTouchX = event.rawX
                        initialTouchY = event.rawY
                        seMovio = false
                        return true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val dx = (event.rawX - initialTouchX).toInt()
                        val dy = (event.rawY - initialTouchY).toInt()
                        if (abs(dx) > 10 || abs(dy) > 10) {
                            seMovio = true
                            ocultarCapsulaAnimada()
                        }
                        if (seMovio) {
                            params.x = initialX + dx
                            params.y = initialY + dy
                            try {
                                windowManager.updateViewLayout(raizVertical, params)
                            } catch (_: Exception) {}
                        }
                        return true
                    }
                }
                return true
            }
        })

        vistaFlotante = raizVertical
        windowManager.addView(raizVertical, params)
    }

    private fun copiarImagenAlPortapapeles(bitmap: Bitmap) {
        try {
            val carpeta = File(cacheDir, "recortes").apply { mkdirs() }
            carpeta.listFiles()?.forEach { it.delete() }

            val archivo = File(carpeta, "recorte_${System.currentTimeMillis()}.png")
            FileOutputStream(archivo).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }

            val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", archivo)
            val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val clip = ClipData.newUri(contentResolver, "Recorte", uri)
            clipboard.setPrimaryClip(clip)

            Toast.makeText(this, "Recorte copiado al portapapeles", Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            Toast.makeText(this, "Error al copiar: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        instancia = null
        vistaFlotante?.let {
            try {
                windowManager.removeView(it)
            } catch (_: Exception) {}
        }
        vistaFlotante = null
        imagenRecortada = null
    }
}
