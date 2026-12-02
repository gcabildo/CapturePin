package com.srcabildini.ScreenPin

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.view.MotionEvent
import android.view.View
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

class VistaSelectorRecorte(context: Context) : View(context) {

    var onRectCambiado: ((RectF) -> Unit)? = null
    var onInicioTrazo: (() -> Unit)? = null

    val rect = RectF()
    private var haySeleccion = false
    private var trazandoNuevo = false
    private var inicioTrazoX = 0f
    private var inicioTrazoY = 0f

    private var modoArrastre = ModoArrastre.NINGUNO
    private var ultimoX = 0f
    private var ultimoY = 0f

    private val radioToque = 70f
    private val tamanoMinimo = 80f

    private val paintFondo = Paint().apply {
        color = Color.parseColor("#99000000")
        style = Paint.Style.FILL
    }

    private val paintLimpiar = Paint().apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
    }

    private val paintBorde = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.STROKE
        strokeWidth = 4f
    }

    private val paintEsquinas = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.STROKE
        strokeWidth = 10f
        strokeCap = Paint.Cap.ROUND
    }

    private enum class ModoArrastre {
        NINGUNO, MOVER, ESQ_SUP_IZQ, ESQ_SUP_DER, ESQ_INF_IZQ, ESQ_INF_DER
    }

    init {
        setLayerType(LAYER_TYPE_SOFTWARE, null)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paintFondo)

        if (!haySeleccion || rect.width() <= 2f || rect.height() <= 2f) return

        canvas.drawRect(rect, paintLimpiar)
        canvas.drawRect(rect, paintBorde)

        val largoEsquina = min(36f, min(rect.width(), rect.height()) / 3f)
        // Superior izquierda
        canvas.drawLine(rect.left, rect.top, rect.left + largoEsquina, rect.top, paintEsquinas)
        canvas.drawLine(rect.left, rect.top, rect.left, rect.top + largoEsquina, paintEsquinas)
        // Superior derecha
        canvas.drawLine(rect.right - largoEsquina, rect.top, rect.right, rect.top, paintEsquinas)
        canvas.drawLine(rect.right, rect.top, rect.right, rect.top + largoEsquina, paintEsquinas)
        // Inferior izquierda
        canvas.drawLine(rect.left, rect.bottom - largoEsquina, rect.left, rect.bottom, paintEsquinas)
        canvas.drawLine(rect.left, rect.bottom, rect.left + largoEsquina, rect.bottom, paintEsquinas)
        // Inferior derecha
        canvas.drawLine(rect.right - largoEsquina, rect.bottom, rect.right, rect.bottom, paintEsquinas)
        canvas.drawLine(rect.right, rect.bottom - largoEsquina, rect.right, rect.bottom, paintEsquinas)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val x = event.x
        val y = event.y

        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                if (!haySeleccion) {
                    trazandoNuevo = true
                    inicioTrazoX = x
                    inicioTrazoY = y
                    rect.set(x, y, x, y)
                    HapticaUtil.tick(context)
                    onInicioTrazo?.invoke()
                    return true
                }

                modoArrastre = detectarZonaToque(x, y)
                if (modoArrastre == ModoArrastre.NINGUNO) {
                    // Iniciar un nuevo trazo libre si toca fuera del cuadro actual
                    trazandoNuevo = true
                    haySeleccion = false
                    inicioTrazoX = x
                    inicioTrazoY = y
                    rect.set(x, y, x, y)
                    HapticaUtil.tick(context)
                    onInicioTrazo?.invoke()
                    invalidate()
                    return true
                }

                ultimoX = x
                ultimoY = y
                HapticaUtil.tick(context)
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                if (trazandoNuevo) {
                    val left = min(inicioTrazoX, x).coerceIn(0f, width.toFloat())
                    val top = min(inicioTrazoY, y).coerceIn(0f, height.toFloat())
                    val right = max(inicioTrazoX, x).coerceIn(0f, width.toFloat())
                    val bottom = max(inicioTrazoY, y).coerceIn(0f, height.toFloat())
                    rect.set(left, top, right, bottom)
                    haySeleccion = rect.width() > 12f && rect.height() > 12f
                    invalidate()
                    return true
                }

                if (modoArrastre == ModoArrastre.NINGUNO) return false

                val dx = x - ultimoX
                val dy = y - ultimoY
                ultimoX = x
                ultimoY = y

                when (modoArrastre) {
                    ModoArrastre.MOVER -> {
                        val nuevoLeft = (rect.left + dx).coerceIn(0f, width - rect.width())
                        val nuevoTop = (rect.top + dy).coerceIn(0f, height - rect.height())
                        rect.offsetTo(nuevoLeft, nuevoTop)
                    }
                    ModoArrastre.ESQ_SUP_IZQ -> {
                        rect.left = (rect.left + dx).coerceIn(0f, rect.right - tamanoMinimo)
                        rect.top = (rect.top + dy).coerceIn(0f, rect.bottom - tamanoMinimo)
                    }
                    ModoArrastre.ESQ_SUP_DER -> {
                        rect.right = (rect.right + dx).coerceIn(rect.left + tamanoMinimo, width.toFloat())
                        rect.top = (rect.top + dy).coerceIn(0f, rect.bottom - tamanoMinimo)
                    }
                    ModoArrastre.ESQ_INF_IZQ -> {
                        rect.left = (rect.left + dx).coerceIn(0f, rect.right - tamanoMinimo)
                        rect.bottom = (rect.bottom + dy).coerceIn(rect.top + tamanoMinimo, height.toFloat())
                    }
                    ModoArrastre.ESQ_INF_DER -> {
                        rect.right = (rect.right + dx).coerceIn(rect.left + tamanoMinimo, width.toFloat())
                        rect.bottom = (rect.bottom + dy).coerceIn(rect.top + tamanoMinimo, height.toFloat())
                    }
                    else -> {}
                }
                invalidate()
                onRectCambiado?.invoke(rect)
                return true
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (trazandoNuevo) {
                    trazandoNuevo = false
                    if (rect.width() < tamanoMinimo || rect.height() < tamanoMinimo) {
                        val cx = rect.centerX()
                        val cy = rect.centerY()
                        val mitad = tamanoMinimo / 2f
                        rect.set(
                            (cx - mitad).coerceIn(0f, width - tamanoMinimo),
                            (cy - mitad).coerceIn(0f, height - tamanoMinimo),
                            (cx + mitad).coerceIn(tamanoMinimo, width.toFloat()),
                            (cy + mitad).coerceIn(tamanoMinimo, height.toFloat())
                        )
                    }
                    haySeleccion = true
                    invalidate()
                    HapticaUtil.click(context)
                    onRectCambiado?.invoke(rect)
                } else if (modoArrastre != ModoArrastre.NINGUNO) {
                    HapticaUtil.tick(context)
                    onRectCambiado?.invoke(rect)
                }
                modoArrastre = ModoArrastre.NINGUNO
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    private fun detectarZonaToque(x: Float, y: Float): ModoArrastre {
        if (abs(x - rect.left) <= radioToque && abs(y - rect.top) <= radioToque) {
            return ModoArrastre.ESQ_SUP_IZQ
        }
        if (abs(x - rect.right) <= radioToque && abs(y - rect.top) <= radioToque) {
            return ModoArrastre.ESQ_SUP_DER
        }
        if (abs(x - rect.left) <= radioToque && abs(y - rect.bottom) <= radioToque) {
            return ModoArrastre.ESQ_INF_IZQ
        }
        if (abs(x - rect.right) <= radioToque && abs(y - rect.bottom) <= radioToque) {
            return ModoArrastre.ESQ_INF_DER
        }
        if (rect.contains(x, y)) {
            return ModoArrastre.MOVER
        }
        return ModoArrastre.NINGUNO
    }
}
