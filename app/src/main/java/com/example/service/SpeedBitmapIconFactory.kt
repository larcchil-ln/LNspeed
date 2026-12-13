package com.example.service

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import androidx.core.graphics.drawable.IconCompat
import com.example.utils.FormattedSpeed

object SpeedBitmapIconFactory {

  fun createSpeedIcon(speed: FormattedSpeed): IconCompat {
    val size = 72
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)

    val valueText = speed.value
    val unitText = speed.unit

    val valuePaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
        textSize =
          when {
            valueText.length <= 2 -> 42f
            valueText.length == 3 -> 36f
            valueText.length == 4 -> 30f
            else -> 25f
          }
      }

    val unitPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
        textSize = 21f
      }

    val centerX = size / 2f
    // Top half: numeric value
    canvas.drawText(valueText, centerX, 38f, valuePaint)
    // Bottom half: unit (B/s, KB/s, MB/s)
    canvas.drawText(unitText, centerX, 66f, unitPaint)

    return IconCompat.createWithBitmap(bitmap)
  }
}
