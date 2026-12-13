package com.example.service

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import androidx.core.graphics.drawable.IconCompat
import com.example.utils.FormattedSpeed

/**
 * Menggambar ikon kecil notifikasi (yang tampil di status bar).
 *
 * Status bar (terutama Samsung One UI) memaksa ikon notifikasi menjadi kotak persegi,
 * jadi kanvas dibuat persegi dan teks (angka di atas, unit di bawah) dihitung otomatis
 * agar memenuhi seluruh kotak.
 */
object SpeedBitmapIconFactory {

  private const val SIZE = 96

  // Porsi tinggi kotak untuk angka (atas) dan unit (bawah).
  private const val VALUE_ZONE = 0.58f
  private const val UNIT_ZONE = 0.36f

  private const val REF_TEXT_SIZE = 100f

  fun createSpeedIcon(speed: FormattedSpeed): IconCompat {
    val bitmap = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val centerX = SIZE / 2f
    val sizeF = SIZE.toFloat()

    // Angka: tinggi acuan selalu digit "0" supaya baseline stabil.
    val valuePaint = newPaint()
    val valueMaxHeight = sizeF * VALUE_ZONE
    fitText(valuePaint, speed.value, sizeF, valueMaxHeight, heightRef = "0")
    canvas.drawText(speed.value, centerX, valueMaxHeight, valuePaint)

    // Unit: rapatkan ke dasar kotak.
    val unitPaint = newPaint()
    val unitMaxHeight = sizeF * UNIT_ZONE
    fitText(unitPaint, speed.unit, sizeF, unitMaxHeight, heightRef = speed.unit)
    val unitBounds = Rect()
    unitPaint.getTextBounds(speed.unit, 0, speed.unit.length, unitBounds)
    val unitBaseline = (sizeF - 1f) - unitBounds.bottom
    canvas.drawText(speed.unit, centerX, unitBaseline, unitPaint)

    return IconCompat.createWithBitmap(bitmap)
  }

  private fun newPaint(): Paint =
    Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.WHITE
      textAlign = Paint.Align.CENTER
      typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
    }

  private fun fitText(
    paint: Paint,
    text: String,
    maxWidth: Float,
    maxHeight: Float,
    heightRef: String,
  ) {
    paint.textSize = REF_TEXT_SIZE
    val bounds = Rect()
    paint.getTextBounds(heightRef, 0, heightRef.length, bounds)
    val refHeight = bounds.height().toFloat().coerceAtLeast(1f)
    val refWidth = paint.measureText(text).coerceAtLeast(1f)
    val scale = minOf(maxHeight / refHeight, maxWidth / refWidth)
    paint.textSize = REF_TEXT_SIZE * scale
  }
}
