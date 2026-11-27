package com.example.aplicacionrecorte

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.view.MotionEvent
import android.view.View
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

class VistaSelectorRecorte(context: Context) : View(context) {

    private enum class ModoInteraccion {
        NINGUNO,
        MOVER_VENTANA,
        ESQUINA_SUP_IZQ,
        ESQUINA_SUP_DER,
        ESQUINA_INF_IZQ,
        ESQUINA_INF_DER,
        DIBUJAR_NUEVO
    }

    private var modoActual = ModoInteraccion.NINGUNO
    private var ultimoX = 0f
    private var ultimoY = 0f
    private var anclaX = 0f
    private var anclaY = 0f

    val rect = RectF()
    var tieneSeleccion = false
        private set

    var onRectCambiado: ((RectF) -> Unit)? = null
    var onInicioTrazo: (() -> Unit)? = null
    var onFinTrazo: ((Boolean) -> Unit)? = null

    private val radioTactilEsquina = 75f
    private val tamanoMinimo = 60f

    private val pinturaOscura = Paint().apply {
        color = Color.parseColor("#B8000000")
        style = Paint.Style.FILL
    }

    private val pinturaBorde = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#CCFFFFFF")
        style = Paint.Style.STROKE
        strokeWidth = 2.5f
    }

    private val pinturaEsquina = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.STROKE
        strokeWidth = 10f
        strokeCap = Paint.Cap.ROUND
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()

        if (!tieneSeleccion || rect.isEmpty) {
            // Pantalla completamente oscurecida esperando el primer trazo libre
            canvas.drawRect(0f, 0f, w, h, pinturaOscura)
            return
        }

        // 4 bloques oscuros alrededor del recorte
        canvas.drawRect(0f, 0f, w, rect.top, pinturaOscura)
        canvas.drawRect(0f, rect.bottom, w, h, pinturaOscura)
        canvas.drawRect(0f, rect.top, rect.left, rect.bottom, pinturaOscura)
        canvas.drawRect(rect.right, rect.top, w, rect.bottom, pinturaOscura)

        // Borde fino del área iluminada
        canvas.drawRect(rect, pinturaBorde)

        // Escuadras de líneas blancas en las 4 esquinas
        val largoLinea = min(40f, min(rect.width(), rect.height()) / 3f)

        // Superior izquierda
        canvas.drawLine(rect.left, rect.top, rect.left + largoLinea, rect.top, pinturaEsquina)
        canvas.drawLine(rect.left, rect.top, rect.left, rect.top + largoLinea, pinturaEsquina)

        // Superior derecha
        canvas.drawLine(rect.right - largoLinea, rect.top, rect.right, rect.top, pinturaEsquina)
        canvas.drawLine(rect.right, rect.top, rect.right, rect.top + largoLinea, pinturaEsquina)

        // Inferior izquierda
        canvas.drawLine(rect.left, rect.bottom, rect.left + largoLinea, rect.bottom, pinturaEsquina)
        canvas.drawLine(rect.left, rect.bottom - largoLinea, rect.left, rect.bottom, pinturaEsquina)

        // Inferior derecha
        canvas.drawLine(rect.right - largoLinea, rect.bottom, rect.right, rect.bottom, pinturaEsquina)
        canvas.drawLine(rect.right, rect.bottom - largoLinea, rect.right, rect.bottom, pinturaEsquina)

        onRectCambiado?.invoke(rect)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val x = event.x.coerceIn(0f, width.toFloat())
        val y = event.y.coerceIn(0f, height.toFloat())

        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                ultimoX = x
                ultimoY = y
                onInicioTrazo?.invoke()

                if (!tieneSeleccion) {
                    modoActual = ModoInteraccion.DIBUJAR_NUEVO
                    anclaX = x
                    anclaY = y
                    rect.set(x, y, x, y)
                    tieneSeleccion = true
                } else {
                    modoActual = detectarZonaTocada(x, y)
                    if (modoActual == ModoInteraccion.DIBUJAR_NUEVO) {
                        anclaX = x
                        anclaY = y
                        rect.set(x, y, x, y)
                    }
                }
                invalidate()
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                val dx = x - ultimoX
                val dy = y - ultimoY

                when (modoActual) {
                    ModoInteraccion.MOVER_VENTANA -> {
                        var nuevoDx = dx
                        var nuevoDy = dy
                        if (rect.left + nuevoDx < 0f) nuevoDx = -rect.left
                        if (rect.right + nuevoDx > width) nuevoDx = width - rect.right
                        if (rect.top + nuevoDy < 0f) nuevoDy = -rect.top
                        if (rect.bottom + nuevoDy > height) nuevoDy = height - rect.bottom
                        rect.offset(nuevoDx, nuevoDy)
                    }

                    ModoInteraccion.ESQUINA_SUP_IZQ -> {
                        rect.left = min(x, rect.right - tamanoMinimo)
                        rect.top = min(y, rect.bottom - tamanoMinimo)
                    }

                    ModoInteraccion.ESQUINA_SUP_DER -> {
                        rect.right = max(x, rect.left + tamanoMinimo)
                        rect.top = min(y, rect.bottom - tamanoMinimo)
                    }

                    ModoInteraccion.ESQUINA_INF_IZQ -> {
                        rect.left = min(x, rect.right - tamanoMinimo)
                        rect.bottom = max(y, rect.top + tamanoMinimo)
                    }

                    ModoInteraccion.ESQUINA_INF_DER -> {
                        rect.right = max(x, rect.left + tamanoMinimo)
                        rect.bottom = max(y, rect.top + tamanoMinimo)
                    }

                    ModoInteraccion.DIBUJAR_NUEVO -> {
                        rect.set(
                            min(anclaX, x),
                            min(anclaY, y),
                            max(anclaX, x),
                            max(anclaY, y)
                        )
                    }

                    ModoInteraccion.NINGUNO -> {}
                }

                ultimoX = x
                ultimoY = y
                invalidate()
                return true
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (rect.width() < 25f && rect.height() < 25f) {
                    // Si solo fue un toque accidental sin arrastrar, reiniciamos la selección
                    rect.setEmpty()
                    tieneSeleccion = false
                    modoActual = ModoInteraccion.NINGUNO
                    invalidate()
                    onFinTrazo?.invoke(false)
                    return true
                }

                if (rect.width() < tamanoMinimo) {
                    rect.right = min(width.toFloat(), rect.left + tamanoMinimo)
                }
                if (rect.height() < tamanoMinimo) {
                    rect.bottom = min(height.toFloat(), rect.top + tamanoMinimo)
                }

                modoActual = ModoInteraccion.NINGUNO
                invalidate()
                onFinTrazo?.invoke(true)
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    private fun detectarZonaTocada(x: Float, y: Float): ModoInteraccion {
        if (hypot(x - rect.left, y - rect.top) <= radioTactilEsquina) return ModoInteraccion.ESQUINA_SUP_IZQ
        if (hypot(x - rect.right, y - rect.top) <= radioTactilEsquina) return ModoInteraccion.ESQUINA_SUP_DER
        if (hypot(x - rect.left, y - rect.bottom) <= radioTactilEsquina) return ModoInteraccion.ESQUINA_INF_IZQ
        if (hypot(x - rect.right, y - rect.bottom) <= radioTactilEsquina) return ModoInteraccion.ESQUINA_INF_DER

        if (rect.contains(x, y)) return ModoInteraccion.MOVER_VENTANA

        return ModoInteraccion.DIBUJAR_NUEVO
    }
}
