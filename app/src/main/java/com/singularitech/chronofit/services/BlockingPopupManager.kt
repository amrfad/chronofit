package com.singularitech.chronofit.services

import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.singularitech.chronofit.data.local.AppPolicyType
import com.singularitech.chronofit.data.preferences.ThemeMode
import com.singularitech.chronofit.data.preferences.UserSettings
import com.singularitech.chronofit.domain.credits.CreditCalculator

class BlockingPopupManager(private val context: Context) {

    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val mainHandler = Handler(Looper.getMainLooper())

    private var overlayView: View? = null
    private var activePackageName: String? = null

    fun isShowing(): Boolean = overlayView != null

    fun isShowingFor(packageName: String): Boolean {
        return overlayView != null && activePackageName == packageName
    }

    fun show(
        request: BlockRequest,
        appIcon: Drawable?,
        settings: UserSettings,
        cooldownRemainingSeconds: Long,
        onStartExercise: () -> Unit,
        onDismiss: () -> Unit,
        onEmergencyBypass: () -> Unit
    ) {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            mainHandler.post {
                show(
                    request = request,
                    appIcon = appIcon,
                    settings = settings,
                    cooldownRemainingSeconds = cooldownRemainingSeconds,
                    onStartExercise = onStartExercise,
                    onDismiss = onDismiss,
                    onEmergencyBypass = onEmergencyBypass
                )
            }
            return
        }

        dismissImmediate()

        val isDark = when (settings.themeMode) {
            ThemeMode.DARK -> true
            ThemeMode.LIGHT -> false
            ThemeMode.SYSTEM -> {
                val nightFlags = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
                nightFlags == Configuration.UI_MODE_NIGHT_YES
            }
        }

        val cardBg = if (isDark) Color.parseColor("#141614") else Color.parseColor("#F6F5F0")
        val cardStroke = if (isDark) Color.parseColor("#252825") else Color.parseColor("#E2E0D8")
        val primaryColor = if (isDark) Color.parseColor("#A3E635") else Color.parseColor("#166534")
        val onPrimaryColor = if (isDark) Color.parseColor("#132600") else Color.parseColor("#FFFFFF")
        val secondaryTextColor = if (isDark) Color.parseColor("#939790") else Color.parseColor("#5C5E58")
        val titleColor = if (isDark) Color.parseColor("#F2F1EC") else Color.parseColor("#111210")
        val accentTextColor = if (isDark) Color.parseColor("#FF6B3D") else Color.parseColor("#D9481E")
        val outlineBtnBg = if (isDark) Color.parseColor("#1D201D") else Color.parseColor("#ECEAE2")

        val root = FrameLayout(context).apply {
            setBackgroundColor(Color.parseColor("#A6000000"))
            setPadding(dp(24), dp(24), dp(24), dp(24))
            isClickable = true
            isFocusable = true
        }

        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            elevation = dp(12).toFloat()
            setPadding(dp(24), dp(24), dp(24), dp(20))
            background = GradientDrawable().apply {
                setColor(cardBg)
                cornerRadius = dp(24).toFloat()
                setStroke(dp(1), cardStroke)
            }
            isClickable = true
            alpha = 0f
            scaleX = 0.94f
            scaleY = 0.94f
        }

        val brandLabel = TextView(context).apply {
            text = "CHRONOFIT"
            setTextColor(primaryColor)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.DEFAULT_BOLD
            letterSpacing = 0.12f
        }
        card.addView(brandLabel)

        if (appIcon != null) {
            val iconView = ImageView(context).apply {
                setImageDrawable(appIcon)
                layoutParams = LinearLayout.LayoutParams(dp(56), dp(56)).apply {
                    topMargin = dp(16)
                }
            }
            card.addView(iconView)
        }

        val titleView = TextView(context).apply {
            text = if (request.mode == AppPolicyType.PUSHUP_TO_UNLOCK) {
                "Take a moment before you scroll."
            } else {
                "Not enough screen-time credits."
            }
            setTextColor(titleColor)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(14)
            }
        }
        card.addView(titleView)

        val messageView = TextView(context).apply {
            text = if (request.mode == AppPolicyType.PUSHUP_TO_UNLOCK) {
                "Complete ${request.requiredPushUps} push-ups to unlock ${request.appName}."
            } else {
                "Complete push-ups to earn more screen time for ${request.appName}."
            }
            setTextColor(secondaryTextColor)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(8)
            }
        }
        card.addView(messageView)

        if (request.mode == AppPolicyType.PUSHUP_TO_UNLOCK) {
            val subNote = TextView(context).apply {
                text = "You activated this lock intentionally."
                setTextColor(accentTextColor)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    topMargin = dp(6)
                }
            }
            card.addView(subNote)
        }

        val startButton = Button(context).apply {
            text = if (request.mode == AppPolicyType.PUSHUP_TO_UNLOCK) {
                "Start ${request.requiredPushUps} Push-ups"
            } else {
                "Start Exercise"
            }
            isAllCaps = false
            setTextColor(onPrimaryColor)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            typeface = Typeface.DEFAULT_BOLD
            background = GradientDrawable().apply {
                setColor(primaryColor)
                cornerRadius = dp(14).toFloat()
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(50)
            ).apply {
                topMargin = dp(20)
            }
            setOnClickListener {
                dismissImmediate()
                onStartExercise()
            }
        }
        card.addView(startButton)

        val closeButton = Button(context).apply {
            text = "Close"
            isAllCaps = false
            setTextColor(titleColor)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            background = GradientDrawable().apply {
                setColor(outlineBtnBg)
                cornerRadius = dp(14).toFloat()
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(46)
            ).apply {
                topMargin = dp(10)
            }
            setOnClickListener {
                dismissImmediate()
                onDismiss()
            }
        }
        card.addView(closeButton)

        if (request.mode == AppPolicyType.PUSHUP_TO_UNLOCK && settings.emergencyBypassEnabled) {
            var awaitingConfirm = false
            val bypassButton = TextView(context).apply {
                text = if (cooldownRemainingSeconds > 0L) {
                    "Emergency override in ${CreditCalculator.formatDuration(cooldownRemainingSeconds)}"
                } else {
                    "Emergency Override (${settings.emergencyBypassMinutes} min)"
                }
                setTextColor(secondaryTextColor)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                gravity = Gravity.CENTER
                setPadding(dp(12), dp(12), dp(12), dp(4))
                isEnabled = cooldownRemainingSeconds <= 0L
                setOnClickListener {
                    if (!awaitingConfirm) {
                        awaitingConfirm = true
                        text = "Tap again to confirm ${settings.emergencyBypassMinutes}m override"
                        setTextColor(accentTextColor)
                    } else {
                        dismissImmediate()
                        onEmergencyBypass()
                    }
                }
            }
            card.addView(bypassButton)
        }

        val cardParams = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.CENTER
        )
        root.addView(card, cardParams)

        val layoutParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.CENTER
        }

        runCatching {
            windowManager.addView(root, layoutParams)
            overlayView = root
            activePackageName = request.packageName
            card.animate()
                .alpha(1f)
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(180L)
                .start()
        }
    }

    fun dismiss() {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            dismissImmediate()
        } else {
            mainHandler.post { dismissImmediate() }
        }
    }

    private fun dismissImmediate() {
        overlayView?.let { view ->
            runCatching { windowManager.removeViewImmediate(view) }
        }
        overlayView = null
        activePackageName = null
    }

    private fun dp(value: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            context.resources.displayMetrics
        ).toInt()
    }
}
