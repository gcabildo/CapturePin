package com.srcabildini.ScreenPin

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.util.TypedValue
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream

class EditorRecorteOverlay(
    private val context: Context,
    private var capturaCompleta: Bitmap?
) {
    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private var vistaRaiz: FrameLayout? = null
    private var animandoFijado = false
    private var barraVisible = false

    fun mostrar() {
        val bitmap = capturaCompleta ?: return

        val contenedor = object : FrameLayout(context) {
            override fun dispatchKeyEvent(event: KeyEvent): Boolean {
                if (event.keyCode == KeyEvent.KEYCODE_BACK && event.action == KeyEvent.ACTION_UP) {
                    if (!animandoFijado) cerrar()
                    return true
                }
                return super.dispatchKeyEvent(event)
            }
        }.apply {
            isFocusableInTouchMode = true
            requestFocus()
        }

        val fondoCaptura = ImageView(context).apply {
            setImageBitmap(bitmap)
            scaleType = ImageView.ScaleType.FIT_XY
        }

        val fondoGuia = GradientDrawable().apply {
            setColor(Color.parseColor("#CC1E1E1E"))
            cornerRadius = 60f
        }

        val textoGuia = TextView(context).apply {
            text = "Arrastra para recortar"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            background = fondoGuia
            setPadding(48, 24, 48, 24)
            elevation = 14f
            alpha = 0f
        }

        val fondoCapsula = GradientDrawable().apply {
            setColor(Color.parseColor("#EE222222"))
            cornerRadius = 60f
        }

        val barraCapsula = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            background = fondoCapsula
            setPadding(24, 10, 24, 10)
            elevation = 16f
            visibility = View.GONE
            alpha = 0f
        }

        val selector = VistaSelectorRecorte(context).apply {
            alpha = 0f
        }

        selector.onInicioTrazo = {
            if (textoGuia.visibility == View.VISIBLE) {
                textoGuia.animate()
                    .alpha(0f)
                    .setDuration(140L)
                    .withEndAction {
                        textoGuia.visibility = View.GONE
                    }
                    .start()
            }
        }

        fun actualizarPosicionBarra(rect: RectF) {
            if (!barraVisible) {
                barraVisible = true
                barraCapsula.visibility = View.VISIBLE
                barraCapsula.scaleX = 0.8f
                barraCapsula.scaleY = 0.8f
                barraCapsula.animate()
                    .alpha(1f)
                    .scaleX(1f)
                    .scaleY(1f)
                    .setDuration(180L)
                    .setInterpolator(OvershootInterpolator(1.2f))
                    .start()
            }

            barraCapsula.post {
                val anchoBarra = barraCapsula.width.takeIf { it > 0 } ?: 320
                val altoBarra = barraCapsula.height.takeIf { it > 0 } ?: 110
                val centroX = rect.centerX() - (anchoBarra / 2f)
                val maxX = (contenedor.width - anchoBarra - 24f).coerceAtLeast(24f)
                barraCapsula.x = centroX.coerceIn(24f, maxX)

                val margen = 24f
                val posYAbajo = rect.bottom + margen
                val posYArriba = rect.top - altoBarra - margen

                barraCapsula.y = when {
                    posYAbajo + altoBarra <= contenedor.height - 48f -> posYAbajo
                    posYArriba >= 64f -> posYArriba
                    else -> (rect.bottom - altoBarra - margen).coerceAtLeast(64f)
                }
            }
        }

        selector.onRectCambiado = { rect ->
            if (!animandoFijado) {
                actualizarPosicionBarra(rect)
            }
        }

        val btnFijar = ImageButton(context).apply {
            setImageResource(R.drawable.ic_fijar)
            contentDescription = "Fijar en pantalla"
            setBackgroundColor(Color.TRANSPARENT)
            setPadding(32, 18, 32, 18)
            setOnClickListener {
                if (animandoFijado) return@setOnClickListener
                performHapticFeedback(
                    HapticFeedbackConstants.CONTEXT_CLICK,
                    HapticFeedbackConstants.FLAG_IGNORE_VIEW_SETTING
                )
                val recorte = recortarBitmap(bitmap, selector, contenedor)
                if (recorte != null) {
                    animarYFijar(contenedor, fondoCaptura, selector, barraCapsula, recorte)
                }
            }
        }

        val btnCopiar = ImageButton(context).apply {
            setImageResource(R.drawable.ic_copiar)
            contentDescription = "Copiar al portapapeles"
            setBackgroundColor(Color.TRANSPARENT)
            setPadding(32, 18, 32, 18)
            setOnClickListener {
                if (animandoFijado) return@setOnClickListener
                performHapticFeedback(
                    HapticFeedbackConstants.CONFIRM,
                    HapticFeedbackConstants.FLAG_IGNORE_VIEW_SETTING
                )
                val recorte = recortarBitmap(bitmap, selector, contenedor)
                if (recorte != null) {
                    copiarImagenAlPortapapeles(recorte)
                }
                cerrar()
            }
        }

        val btnCerrar = ImageButton(context).apply {
            setImageResource(R.drawable.ic_cerrar)
            contentDescription = "Cancelar"
            setBackgroundColor(Color.TRANSPARENT)
            setPadding(32, 18, 32, 18)
            setOnClickListener {
                if (!animandoFijado) {
                    performHapticFeedback(
                        HapticFeedbackConstants.CLOCK_TICK,
                        HapticFeedbackConstants.FLAG_IGNORE_VIEW_SETTING
                    )
                    cerrar()
                }
            }
        }

        barraCapsula.addView(btnFijar)
        barraCapsula.addView(btnCopiar)
        barraCapsula.addView(btnCerrar)

        contenedor.addView(fondoCaptura, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT
        ))
        contenedor.addView(selector, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT
        ))
        contenedor.addView(textoGuia, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT,
            FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.CENTER
        ))
        contenedor.addView(barraCapsula, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT,
            FrameLayout.LayoutParams.WRAP_CONTENT
        ))

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

        vistaRaiz = contenedor
        windowManager.addView(contenedor, params)

        // Pulso háptico sutil al congelar pantalla
        contenedor.post {
            contenedor.performHapticFeedback(
                HapticFeedbackConstants.GESTURE_START,
                HapticFeedbackConstants.FLAG_IGNORE_VIEW_SETTING
            )
        }

        selector.animate()
            .alpha(1f)
            .setDuration(220L)
            .setInterpolator(DecelerateInterpolator())
            .start()

        textoGuia.animate()
            .alpha(1f)
            .setDuration(260L)
            .setInterpolator(DecelerateInterpolator())
            .start()
    }

    private fun animarYFijar(
        contenedor: FrameLayout,
        fondoCaptura: ImageView,
        selector: VistaSelectorRecorte,
        barraCapsula: LinearLayout,
        recorte: Bitmap
    ) {
        animandoFijado = true
        ServicioRecorteFlotante.desvanecerYRemoverAnterior()

        val rectOrigen = RectF(selector.rect)
        val grosorBorde = 2
        val bordeTotal = grosorBorde * 2

        val vistaVoladora = ImageView(context).apply {
            setImageBitmap(recorte)
            scaleType = ImageView.ScaleType.FIT_XY
            setBackgroundColor(Color.parseColor("#88444444"))
            setPadding(grosorBorde, grosorBorde, grosorBorde, grosorBorde)
            elevation = 8f
        }

        val anchoFinal = recorte.width + bordeTotal
        val altoFinal = recorte.height + bordeTotal

        val paramsVoladora = FrameLayout.LayoutParams(
            rectOrigen.width().toInt(),
            rectOrigen.height().toInt()
        )
        vistaVoladora.x = rectOrigen.left
        vistaVoladora.y = rectOrigen.top

        contenedor.addView(vistaVoladora, paramsVoladora)

        selector.visibility = View.GONE
        barraCapsula.animate().alpha(0f).setDuration(90).start()
        fondoCaptura.animate().alpha(0f).setDuration(120).start()

        val anchoPantalla = context.resources.displayMetrics.widthPixels
        val altoPantalla = context.resources.displayMetrics.heightPixels
        val margenDerecho = 32
        val destinoX = (anchoPantalla - anchoFinal - margenDerecho).coerceAtLeast(16).toFloat()
        val destinoY = (altoPantalla * 0.25f).toInt().toFloat()

        vistaVoladora.pivotX = 0f
        vistaVoladora.pivotY = 0f
        val escalaX = anchoFinal.toFloat() / rectOrigen.width()
        val escalaY = altoFinal.toFloat() / rectOrigen.height()

        vistaVoladora.animate()
            .x(destinoX)
            .y(destinoY)
            .scaleX(escalaX)
            .scaleY(escalaY)
            .setDuration(300L)
            .setInterpolator(DecelerateInterpolator())
            .withEndAction {
                vistaVoladora.performHapticFeedback(
                    HapticFeedbackConstants.CONFIRM,
                    HapticFeedbackConstants.FLAG_IGNORE_VIEW_SETTING
                )
                ServicioRecorteFlotante.imagenRecortada = recorte
                capturaCompleta = null
                context.startForegroundService(Intent(context, ServicioRecorteFlotante::class.java))

                vistaVoladora.postDelayed({
                    cerrar()
                }, 90L)
            }
            .start()
    }

    private fun recortarBitmap(
        bitmap: Bitmap,
        selector: VistaSelectorRecorte,
        contenedor: FrameLayout
    ): Bitmap? {
        if (contenedor.width == 0 || contenedor.height == 0) return null

        val escalaX = bitmap.width.toFloat() / contenedor.width.toFloat()
        val escalaY = bitmap.height.toFloat() / contenedor.height.toFloat()

        val left = (selector.rect.left * escalaX).toInt().coerceIn(0, bitmap.width - 1)
        val top = (selector.rect.top * escalaY).toInt().coerceIn(0, bitmap.height - 1)
        val width = (selector.rect.width() * escalaX).toInt().coerceIn(1, bitmap.width - left)
        val height = (selector.rect.height() * escalaY).toInt().coerceIn(1, bitmap.height - top)

        return Bitmap.createBitmap(bitmap, left, top, width, height)
    }

    private fun copiarImagenAlPortapapeles(bitmap: Bitmap) {
        try {
            val carpeta = File(context.cacheDir, "recortes").apply { mkdirs() }
            carpeta.listFiles()?.forEach { it.delete() }

            val archivo = File(carpeta, "recorte_${System.currentTimeMillis()}.png")
            FileOutputStream(archivo).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }

            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", archivo)
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val clip = ClipData.newUri(context.contentResolver, "Recorte", uri)
            clipboard.setPrimaryClip(clip)

            Toast.makeText(context, "Recorte copiado al portapapeles", Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            Toast.makeText(context, "Error al copiar: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun cerrar() {
        capturaCompleta = null
        vistaRaiz?.let {
            try {
                windowManager.removeView(it)
            } catch (_: Exception) {}
        }
        vistaRaiz = null
    }
}
