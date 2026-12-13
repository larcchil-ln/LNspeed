package com.example.service

import android.annotation.SuppressLint
import android.app.WallpaperManager
import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import com.example.data.preferences.UserPreferences
import com.example.utils.SpeedFormatter
import kotlin.math.roundToInt

class StatusBarOverlayManager(
  private val context: Context,
  private val onFloatingPositionChanged: (Int, Int) -> Unit,
) {
  private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager

  private var statusBarText: TextView? = null
  private var statusBarParams: WindowManager.LayoutParams? = null

  private var floatingView: LinearLayout? = null
  private var floatingDot: View? = null
  private var floatingText: TextView? = null
  private var floatingParams: WindowManager.LayoutParams? = null

  fun canDrawOverlays(): Boolean = Settings.canDrawOverlays(context)

  fun update(
    totalBytesPerSec: Double,
    downBytesPerSec: Double,
    upBytesPerSec: Double,
    prefs: UserPreferences,
    isActive: Boolean,
  ) {
    if (!isActive || !canDrawOverlays()) {
      removeAll()
      return
    }

    if (prefs.statusBarIndicatorEnabled) {
      showOrUpdateStatusBarIndicator(totalBytesPerSec, prefs)
    } else {
      removeStatusBarIndicator()
    }

    if (prefs.floatingOverlayEnabled) {
      showOrUpdateFloatingOverlay(totalBytesPerSec, downBytesPerSec, upBytesPerSec, prefs)
    } else {
      removeFloatingOverlay()
    }
  }

  private fun showOrUpdateStatusBarIndicator(totalBytesPerSec: Double, prefs: UserPreferences) {
    val speedStr = SpeedFormatter.formatSpeed(totalBytesPerSec, prefs.speedUnit).fullText
    if (statusBarText == null) {
      createStatusBarView(prefs)
    }
    val resolvedColor = resolveSystemBarColor(prefs.indicatorColorInt)
    val isLightText = Color.luminance(resolvedColor) > 0.5f

    statusBarText?.apply {
      text = speedStr
      setTextColor(resolvedColor)
      if (isLightText) {
        setShadowLayer(2f, 0f, 1f, 0x88000000.toInt())
      } else {
        setShadowLayer(0f, 0f, 0f, Color.TRANSPARENT)
      }
    }
    statusBarParams?.let { params ->
      val desiredX = computeStatusBarXOffsetPx(prefs.statusBarOffsetDp)
      if (params.x != desiredX) {
        params.x = desiredX
        try {
          windowManager.updateViewLayout(statusBarText, params)
        } catch (_: Exception) {}
      }
    }
  }

  private fun createStatusBarView(prefs: UserPreferences) {
    val density = context.resources.displayMetrics.density
    val resolvedColor = resolveSystemBarColor(prefs.indicatorColorInt)

    // Clean text-only speed indicator matching Android status bar typography (no box/dot)
    val textView =
      TextView(context).apply {
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        fontFeatureSettings = "tnum"
        setTextColor(resolvedColor)
        maxLines = 1
        setPadding((2 * density).roundToInt(), 0, (2 * density).roundToInt(), 0)
      }

    val statusBarHeight = getStatusBarHeightPx()
    val textHeight = (18 * density).roundToInt()
    val topY = ((statusBarHeight - textHeight) / 2).coerceAtLeast((4 * density).roundToInt())

    val type =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
      } else {
        @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE
      }

    val params =
      WindowManager.LayoutParams(
          WindowManager.LayoutParams.WRAP_CONTENT,
          WindowManager.LayoutParams.WRAP_CONTENT,
          type,
          WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
          PixelFormat.TRANSLUCENT,
        )
        .apply {
          gravity = Gravity.TOP or Gravity.START
          x = computeStatusBarXOffsetPx(prefs.statusBarOffsetDp)
          y = topY
        }

    try {
      windowManager.addView(textView, params)
      statusBarText = textView
      statusBarParams = params
    } catch (_: Exception) {
      statusBarText = null
    }
  }

  private fun resolveSystemBarColor(configuredColorInt: Int): Int {
    if (configuredColorInt != 0) return configuredColorInt
    val nightMode =
      context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
    if (nightMode == Configuration.UI_MODE_NIGHT_YES) {
      return 0xF2FFFFFF.toInt()
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
      try {
        val wpColors =
          WallpaperManager.getInstance(context).getWallpaperColors(WallpaperManager.FLAG_SYSTEM)
        if (wpColors != null) {
          val supportsDarkText =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
              (wpColors.colorHints and android.app.WallpaperColors.HINT_SUPPORTS_DARK_TEXT) != 0
            } else {
              wpColors.primaryColor.luminance() > 0.65f
            }
          if (supportsDarkText) {
            return 0xDE121417.toInt()
          }
        }
      } catch (_: Exception) {}
    }
    return 0xF2FFFFFF.toInt()
  }

  @SuppressLint("ClickableViewAccessibility")
  private fun showOrUpdateFloatingOverlay(
    totalBytesPerSec: Double,
    downBytesPerSec: Double,
    upBytesPerSec: Double,
    prefs: UserPreferences,
  ) {
    val totalStr = SpeedFormatter.formatSpeed(totalBytesPerSec, prefs.speedUnit).fullText
    val downStr = SpeedFormatter.formatSpeed(downBytesPerSec, prefs.speedUnit).fullText
    val upStr = SpeedFormatter.formatSpeed(upBytesPerSec, prefs.speedUnit).fullText

    if (floatingView == null) {
      createFloatingView(prefs)
    }

    val dotColor = if (prefs.indicatorColorInt != 0) prefs.indicatorColorInt else 0xFF10B981.toInt()
    floatingDot?.background = makeDotDrawable(dotColor)
    floatingText?.apply {
      text = "$totalStr  ↓$downStr  ↑$upStr"
      setTextColor(Color.parseColor("#F3F5F7"))
    }
  }

  @SuppressLint("ClickableViewAccessibility")
  private fun createFloatingView(prefs: UserPreferences) {
    val density = context.resources.displayMetrics.density
    val dotColor = if (prefs.indicatorColorInt != 0) prefs.indicatorColorInt else 0xFF10B981.toInt()
    val container =
      LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(
          (10 * density).roundToInt(),
          (6 * density).roundToInt(),
          (10 * density).roundToInt(),
          (6 * density).roundToInt(),
        )
        background =
          GradientDrawable().apply {
            setColor(0xE615191C.toInt())
            cornerRadius = 18 * density
            setStroke((1 * density).roundToInt(), 0xFF2B3137.toInt())
          }
        elevation = 6 * density
      }

    val dotSize = (6 * density).roundToInt()
    val dot =
      View(context).apply {
        layoutParams =
          LinearLayout.LayoutParams(dotSize, dotSize).apply {
            marginEnd = (6 * density).roundToInt()
          }
        background = makeDotDrawable(dotColor)
      }

    val textView =
      TextView(context).apply {
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        fontFeatureSettings = "tnum"
        setTextColor(0xFFF3F5F7.toInt())
        maxLines = 1
      }

    container.addView(dot)
    container.addView(textView)

    val type =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
      } else {
        @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE
      }

    val params =
      WindowManager.LayoutParams(
          WindowManager.LayoutParams.WRAP_CONTENT,
          WindowManager.LayoutParams.WRAP_CONTENT,
          type,
          WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
          PixelFormat.TRANSLUCENT,
        )
        .apply {
          gravity = Gravity.TOP or Gravity.START
          x = prefs.floatingOverlayX
          y = prefs.floatingOverlayY
        }

    container.setOnTouchListener(
      object : View.OnTouchListener {
        private var initialX = 0
        private var initialY = 0
        private var touchX = 0f
        private var touchY = 0f

        override fun onTouch(v: View, event: MotionEvent): Boolean {
          when (event.action) {
            MotionEvent.ACTION_DOWN -> {
              initialX = params.x
              initialY = params.y
              touchX = event.rawX
              touchY = event.rawY
              return true
            }
            MotionEvent.ACTION_MOVE -> {
              params.x = initialX + (event.rawX - touchX).roundToInt()
              params.y = initialY + (event.rawY - touchY).roundToInt()
              try {
                windowManager.updateViewLayout(container, params)
              } catch (_: Exception) {}
              return true
            }
            MotionEvent.ACTION_UP -> {
              onFloatingPositionChanged(params.x, params.y)
              return true
            }
          }
          return false
        }
      }
    )

    try {
      windowManager.addView(container, params)
      floatingView = container
      floatingDot = dot
      floatingText = textView
      floatingParams = params
    } catch (_: Exception) {
      floatingView = null
    }
  }

  private fun computeStatusBarXOffsetPx(userOffsetDp: Int): Int {
    val density = context.resources.displayMetrics.density
    var basePx = (64 * density).roundToInt()

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      try {
        val insets = windowManager.currentWindowMetrics.windowInsets
        val cutout = insets.getInsetsIgnoringVisibility(WindowInsets.Type.displayCutout())
        val displayCutout = insets.displayCutout
        if (displayCutout != null) {
          val screenWidth = windowManager.currentWindowMetrics.bounds.width()
          val leftRect =
            displayCutout.boundingRects.firstOrNull { rect ->
              rect.top < getStatusBarHeightPx() && rect.left < screenWidth / 3
            }
          if (leftRect != null) {
            basePx = maxOf(basePx, leftRect.right + (8 * density).roundToInt())
          }
          if (cutout.left > 0) {
            basePx = maxOf(basePx, cutout.left + (60 * density).roundToInt())
          }
        }
      } catch (_: Exception) {}
    }

    return (basePx + (userOffsetDp * density).roundToInt()).coerceAtLeast(0)
  }

  private fun getStatusBarHeightPx(): Int {
    val resourceId = context.resources.getIdentifier("status_bar_height", "dimen", "android")
    return if (resourceId > 0) {
      context.resources.getDimensionPixelSize(resourceId)
    } else {
      (28 * context.resources.displayMetrics.density).roundToInt()
    }
  }

  private fun makeDotDrawable(colorInt: Int): GradientDrawable {
    return GradientDrawable().apply {
      shape = GradientDrawable.OVAL
      setColor(colorInt)
    }
  }

  fun removeStatusBarIndicator() {
    statusBarText?.let {
      try {
        windowManager.removeView(it)
      } catch (_: Exception) {}
    }
    statusBarText = null
    statusBarParams = null
  }

  fun removeFloatingOverlay() {
    floatingView?.let {
      try {
        windowManager.removeView(it)
      } catch (_: Exception) {}
    }
    floatingView = null
    floatingDot = null
    floatingText = null
    floatingParams = null
  }

  fun removeAll() {
    removeStatusBarIndicator()
    removeFloatingOverlay()
  }
}
