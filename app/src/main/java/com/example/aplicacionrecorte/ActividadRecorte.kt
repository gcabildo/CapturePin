package com.example.aplicacionrecorte

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.RectF
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream

class ActividadRecorte : ComponentActivity() {

    companion object {
        var capturaCompleta: Bitmap? = null
    }

    private var animandoFijado = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)


        overrideActivityTransition(OVERRIDE_TRANSITION_OPEN, 0, 0)
        overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0)
        window.setBackgroundDrawableResource(android.R.color.transparent)


        val bitmapOriginal = capturaCompleta
        if (bitmapOriginal == null) {
            finishAndRemoveTask()
            return
        }

        val contenedor = FrameLayout(this)

        val fondoCaptura = ImageView(this).apply {
            setImageBitmap(bitmapOriginal)
            scaleType = ImageView.ScaleType.FIT_XY
        }

        val selector = VistaSelectorRecorte(this)

        val fondoCapsula = GradientDrawable().apply {
            setColor(Color.parseColor("#E6262626"))
            cornerRadius = 60f
        }

        val barraCapsula = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            background = fondoCapsula
            setPadding(24, 12, 24, 12)
            elevation = 12f
        }

        val btnFijar = crearBotonIcono(R.drawable.ic_fijar, "Fijar arriba") {
            if (animandoFijado) return@crearBotonIcono
            val recorte = obtenerBitmapRecortado(bitmapOriginal, selector) ?: return@crearBotonIcono
            animarYFijar(contenedor, fondoCaptura, selector, barraCapsula, recorte)
        }

        val btnCopiar = crearBotonIcono(R.drawable.ic_copiar, "Copiar al portapapeles") {
            val recorte = obtenerBitmapRecortado(bitmapOriginal, selector) ?: return@crearBotonIcono
            copiarImagenAlPortapapeles(recorte)
            cerrarYLimpiar()
        }

        val btnCerrar = crearBotonIcono(R.drawable.ic_cerrar, "Cerrar") {
            cerrarYLimpiar()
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
        contenedor.addView(barraCapsula, paramsCapsula)

        selector.onRectCambiado = { rect: RectF ->
            barraCapsula.post {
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
        }

        setContentView(contenedor)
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

        val vistaVoladora = ImageView(this).apply {
            setImageBitmap(recorte)
            scaleType = ImageView.ScaleType.FIT_XY
            setBackgroundColor(Color.DKGRAY)
            setPadding(6, 6, 6, 6)
            elevation = 20f
        }

        // Dimensiones finales idénticas a las de ServicioRecorteFlotante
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

        // Destino idéntico al píxel con ServicioRecorteFlotante
        val anchoPantalla = resources.displayMetrics.widthPixels
        val altoPantalla = resources.displayMetrics.heightPixels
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
                capturaCompleta = null
                startForegroundService(Intent(this, ServicioRecorteFlotante::class.java))

                vistaVoladora.postDelayed({
                    vistaVoladora.visibility = View.GONE
                    overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0)
                    finishAndRemoveTask()
                }, 80L)
            }
            .start()
    }


    private fun crearBotonIcono(resId: Int, descripcion: String, accion: () -> Unit): ImageButton {
        return ImageButton(this).apply {
            setImageResource(resId)
            contentDescription = descripcion
            setBackgroundColor(Color.TRANSPARENT)
            setPadding(32, 20, 32, 20)
            setOnClickListener { accion() }
        }
    }

    private fun obtenerBitmapRecortado(bitmapOriginal: Bitmap, selector: VistaSelectorRecorte): Bitmap? {
        val rect = selector.rect
        if (rect.width() < 20f || rect.height() < 20f) {
            Toast.makeText(this, "Selecciona un área válida", Toast.LENGTH_SHORT).show()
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

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (!animandoFijado) cerrarYLimpiar()
    }

    override fun onStop() {
        super.onStop()
        if (!isFinishing && !animandoFijado) {
            cerrarYLimpiar()
        }
    }

    private fun cerrarYLimpiar() {
        capturaCompleta = null
        finishAndRemoveTask()
    }
}
