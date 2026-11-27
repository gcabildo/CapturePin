package com.example.aplicacionrecorte

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.view.animation.AccelerateInterpolator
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
    private val bitmapOriginal: Bitmap
) {
    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private var vistaRaiz: View? = null
    private var animandoFijado = false

    fun mostrar() {
        val contenedor = object : FrameLayout(context) {
            override fun dispatchKeyEvent(event: KeyEvent): Boolean {
                if (event.keyCode == KeyEvent.KEYCODE_BACK && event.action == KeyEvent.ACTION_UP) {
                    cerrar()
                    return true
                }
                return super.dispatchKeyEvent(event)
            }
        }.apply {
            isFocusableInTouchMode = true
            requestFocus()
        }

        val fondoCaptura = ImageView(context).apply {
            setImageBitmap(bitmapOriginal)
            scaleType = ImageView.ScaleType.FIT_XY
        }

        val selector = VistaSelectorRecorte(context).apply {
            alpha = 0f
        }

        // Guía visual inicial centrada ("Arrastra para recortar")
        val fondoGuia = GradientDrawable().apply {
            setColor(Color.parseColor("#CC1F1F1F"))
            cornerRadius = 50f
            setStroke(2, Color.parseColor("#66FFFFFF"))
        }

        val textoGuia = TextView(context).apply {
            text = "✎  Arrastra para recortar"
            setTextColor(Color.WHITE)
            textSize = 15f
            background = fondoGuia
            setPadding(44, 22, 44, 22)
            elevation = 14f
            alpha = 0f
        }

        val paramsGuia = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT,
            FrameLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            gravity = Gravity.CENTER
        }

        // Cápsula oscura redondeada con los 3 íconos
        val fondoCapsula = GradientDrawable().apply {
            setColor(Color.parseColor("#E6262626"))
            cornerRadius = 60f
        }

        val barraCapsula = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            background = fondoCapsula
            setPadding(24, 12, 24, 12)
            elevation = 12f
            visibility = View.GONE
        }

        val btnFijar = crearBotonIcono(R.drawable.ic_fijar, "Fijar arriba") {
            if (animandoFijado) return@crearBotonIcono
            val recorte = obtenerBitmapRecortado(selector) ?: return@crearBotonIcono
            animarYFijar(contenedor, fondoCaptura, selector, barraCapsula, recorte)
        }

        val btnCopiar = crearBotonIcono(R.drawable.ic_copiar, "Copiar al portapapeles") {
            val recorte = obtenerBitmapRecortado(selector) ?: return@crearBotonIcono
            copiarImagenAlPortapapeles(recorte)
            cerrar()
        }

        val btnCerrar = crearBotonIcono(R.drawable.ic_cerrar, "Cerrar") {
            cerrar()
        }

        barraCapsula.addView(btnFijar)
        barraCapsula.addView(btnCopiar)
        barraCapsula.addView(btnCerrar)

        val paramsCapsula = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT,
            FrameLayout.LayoutParams.WRAP_CONTENT
        )

        contenedor.addView(fondoCaptura)
        contenedor.addView(selector)
        contenedor.addView(textoGuia, paramsGuia)
        contenedor.addView(barraCapsula, paramsCapsula)

        fun actualizarPosicionCapsula(rect: RectF) {
            val anchoCapsula = barraCapsula.width
            val altoCapsula = barraCapsula.height
            val margen = 24f

            val xIdeal = rect.centerX() - (anchoCapsula / 2f)
            barraCapsula.x = xIdeal.coerceIn(24f, (contenedor.width - anchoCapsula - 24f).coerceAtLeast(24f))

            val yDebajo = rect.bottom + margen
            barraCapsula.y = if (yDebajo + altoCapsula < contenedor.height - 60f) {
                yDebajo
            } else {
                (rect.top - altoCapsula - margen).coerceAtLeast(60f)
            }
        }

        selector.onRectCambiado = { rect: RectF ->
            if (barraCapsula.visibility == View.VISIBLE) {
                actualizarPosicionCapsula(rect)
            }
        }

        // Al empezar a tocar o arrastrar, ocultamos la guía inicial y la cápsula
        selector.onInicioTrazo = {
            if (textoGuia.visibility == View.VISIBLE) {
                textoGuia.animate()
                    .alpha(0f)
                    .setDuration(120L)
                    .withEndAction { textoGuia.visibility = View.GONE }
                    .start()
            }
            if (barraCapsula.visibility == View.VISIBLE) {
                barraCapsula.animate().cancel()
                barraCapsula.animate()
                    .alpha(0f)
                    .scaleX(0.8f)
                    .scaleY(0.8f)
                    .setDuration(100L)
                    .setInterpolator(AccelerateInterpolator())
                    .withEndAction { barraCapsula.visibility = View.GONE }
                    .start()
            }
        }

        // Al soltar el dedo, si hay un recorte válido mostramos la cápsula con zoom-in
        selector.onFinTrazo = { valido: Boolean ->
            if (valido) {
                barraCapsula.visibility = View.VISIBLE
                barraCapsula.post {
                    actualizarPosicionCapsula(selector.rect)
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
            } else {
                // Si dio un toque vacío sin arrastrar, volvemos a mostrar la guía
                textoGuia.visibility = View.VISIBLE
                textoGuia.animate().alpha(1f).setDuration(150L).start()
            }
        }

        val paramsVentana = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }

        vistaRaiz = contenedor
        windowManager.addView(contenedor, paramsVentana)

        // Desvanecido suave inicial del velo oscuro y la guía
        selector.animate()
            .alpha(1f)
            .setDuration(220L)
            .setInterpolator(DecelerateInterpolator())
            .start()

        textoGuia.animate()
            .alpha(1f)
            .setDuration(250L)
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

        val vistaVoladora = ImageView(context).apply {
            setImageBitmap(recorte)
            scaleType = ImageView.ScaleType.FIT_XY
            setBackgroundColor(Color.DKGRAY)
            setPadding(6, 6, 6, 6)
            elevation = 20f
        }

        val anchoFinal = recorte.width + 12
        val altoFinal = recorte.height + 12

        val paramsVoladora = FrameLayout.LayoutParams(
            rectOrigen.width().toInt(),
            rectOrigen.height().toInt()
        )
        vistaVoladora.x = rectOrigen.left
        vistaVoladora.y = rectOrigen.top

        contenedor.addView(vistaVoladora, paramsVoladora)

        barraCapsula.animate().alpha(0f).setDuration(100).start()
        selector.animate().alpha(0f).setDuration(100).start()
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
            .setDuration(320L)
            .setInterpolator(DecelerateInterpolator())
            .withEndAction {
                ServicioRecorteFlotante.imagenRecortada = recorte
                context.startForegroundService(Intent(context, ServicioRecorteFlotante::class.java))

                vistaVoladora.postDelayed({
                    cerrar()
                }, 80L)
            }
            .start()
    }

    private fun crearBotonIcono(resId: Int, descripcion: String, accion: () -> Unit): ImageButton {
        return ImageButton(context).apply {
            setImageResource(resId)
            contentDescription = descripcion
            setBackgroundColor(Color.TRANSPARENT)
            setPadding(32, 20, 32, 20)
            setOnClickListener { accion() }
        }
    }

    private fun obtenerBitmapRecortado(selector: VistaSelectorRecorte): Bitmap? {
        val rect = selector.rect
        if (!selector.tieneSeleccion || rect.width() < 20f || rect.height() < 20f) {
            Toast.makeText(context, "Arrastra el dedo para seleccionar un área", Toast.LENGTH_SHORT).show()
            return null
        }

        val escalaX = bitmapOriginal.width.toFloat() / selector.width.toFloat()
        val escalaY = bitmapOriginal.height.toFloat() / selector.height.toFloat()

        val left = (rect.left * escalaX).toInt().coerceIn(0, bitmapOriginal.width - 1)
        val top = (rect.top * escalaY).toInt().coerceIn(0, bitmapOriginal.height - 1)
        val width = (rect.width() * escalaX).toInt().coerceAtMost(bitmapOriginal.width - left)
        val height = (rect.height() * escalaY).toInt().coerceAtMost(bitmapOriginal.height - top)

        return Bitmap.createBitmap(bitmapOriginal, left, top, width, height)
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

    fun cerrar() {
        vistaRaiz?.let {
            try {
                windowManager.removeView(it)
            } catch (_: Exception) {}
        }
        vistaRaiz = null
    }
}
