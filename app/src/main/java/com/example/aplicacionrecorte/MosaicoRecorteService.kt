package com.example.aplicacionrecorte

import android.app.PendingIntent
import android.content.Intent
import android.service.quicksettings.TileService

class MosaicoRecorteService : TileService() {

    override fun onClick() {
        super.onClick()

        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }

        // En Android 14+ / 17 es obligatorio usar PendingIntent para abrir una Activity desde un Tile
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Cierra automáticamente el panel de notificaciones y lanza el recorte
        startActivityAndCollapse(pendingIntent)
    }
}
