package com.srcabildini.ScreenPin

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

object HapticaUtil {

    private fun obtenerVibrador(context: Context): Vibrator? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                manager?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
        } catch (_: Exception) {
            null
        }
    }

    /** Pulso ultra sutil tipo tic de reloj (iniciar trazo, doble toque) */
    fun tick(context: Context) {
        vibrarPredefinido(context, VibrationEffect.EFFECT_TICK, 15L, 70)
    }

    /** Clic seco y preciso estilo iOS (soltar dedo, tocar recorte) */
    fun click(context: Context) {
        vibrarPredefinido(context, VibrationEffect.EFFECT_CLICK, 22L, 120)
    }

    /** Confirmación firme y limpia (fijar recorte, aterrizar, copiar) */
    fun confirmar(context: Context) {
        vibrarPredefinido(context, VibrationEffect.EFFECT_HEAVY_CLICK, 30L, 170)
    }

    private fun vibrarPredefinido(context: Context, efectoId: Int, msFallback: Long, amplitudFallback: Int) {
        val vibrador = obtenerVibrador(context) ?: return
        if (!vibrador.hasVibrator()) return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                vibrador.vibrate(VibrationEffect.createPredefined(efectoId))
            } else {
                vibrador.vibrate(VibrationEffect.createOneShot(msFallback, amplitudFallback))
            }
        } catch (_: Exception) {
            try {
                vibrador.vibrate(VibrationEffect.createOneShot(msFallback, amplitudFallback))
            } catch (_: Exception) {}
        }
    }
}
