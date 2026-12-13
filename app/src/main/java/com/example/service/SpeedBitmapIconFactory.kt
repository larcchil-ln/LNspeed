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
 * Tata letak: angka dan unit sejajar satu baris ("12.5 KB/s"), unit di sebelah kanan angka
 * dengan ukuran lebih kecil tetapi berada di garis dasar yang sama.
 * Ukuran teks dihitung otomatis supaya selalu muat dan sebesar mungkin.
 */
object SpeedBitmapIconFactory {

  // Kanvas lebar supaya teks sejajar bisa tetap besar.
  private const val WIDTH = 200
  private const val HEIGHT = 72

  // Tinggi digit maksimal (porsi dari tinggi kanvas).
  private const val VALUE_HEIGHT_RATIO = 0.74f

  // Ukuran unit relatif terhadap angka.
  private const val UNIT_SCALE = 0.55f

  // Jarak antara angka dan unit (porsi dari tinggi kanvas).
  private const val GAP_RATIO = 0.08f

  private const val REF_TEXT_SIZE = 100f

  fun createSpeedIcon(speed: FormattedSpeed): IconCompat {
    val bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val w = WIDTH.toFloat()
    val h = HEIGHT.toFloat()
    val gap = h * GAP_RATIO

    val valuePaint = newPaint()
    val unitPaint = newPaint()

    // Ukur pada ukuran acuan, lalu skalakan.
    valuePaint.textSize = REF_TEXT_SIZE
    unitPaint.textSize = REF_TEXT_SIZE * UNIT_SCALE

    val digitBounds = Rect()
    valuePaint.getTextBounds("0", 0, 1, digitBounds)
    val refDigitHeight = digitBounds.height().toFloat().coerceAtLeast(1f)

    val refValueWidth = valuePaint.measureText(speed.value)
    val refUnitWidth = unitPaint.measureText(speed.unit)
    val refTotalWidth = (refValueWidth + refUnitWidth).coerceAtLeast(1f)

    val scaleByHeight = (h * VALUE_HEIGHT_RATIO) / refDigitHeight
    val scaleByWidth = (w - gap) / refTotalWidth
    val scale = minOf(scaleByHeight, scaleByWidth)

    valuePaint.textSize = REF_TEXT_SIZE * scale
    unitPaint.textSize = REF_TEXT_SIZE * UNIT_SCALE * scale

    val valueWidth = valuePaint.measureText(speed.value)
    val unitWidth = unitPaint.measureText(speed.unit)
    val totalWidth = valueWidth + gap + unitWidth

    // Garis dasar bersama: digit dipusatkan secara vertikal.
    valuePaint.getTextBounds("0", 0, 1, digitBounds)
    val digitHeight = digitBounds.height().toFloat()
    val baseline = h / 2f + digitHeight / 2f

    val startX = (w - totalWidth) / 2f
    canvas.drawText(speed.value, startX, baseline, valuePaint)
    canvas.drawText(speed.unit, startX + valueWidth + gap, baseline, unitPaint)

    return IconCompat.createWithBitmap(bitmap)
  }

  private fun newPaint(): Paint =
    Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.WHITE
      textAlign = Paint.Align.LEFT
      typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
    }
}
