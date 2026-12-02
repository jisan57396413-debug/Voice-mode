package com.example.overlay

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.audio.BuiltInSounds
import com.example.audio.CustomPrankClip
import com.example.audio.VoiceEngineController
import com.example.audio.VoicePresetId
import com.example.audio.VoicePresets
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlin.math.abs

class FloatingOverlayService : Service() {

    companion object {
        private const val CHANNEL_ID = "voicemod_overlay_channel"
        private const val NOTIFICATION_ID = 4091
        const val ACTION_STOP = "com.example.overlay.ACTION_STOP"

        fun start(context: Context) {
            val intent = Intent(context, FloatingOverlayService::class.java)
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, FloatingOverlayService::class.java))
        }
    }

    private lateinit var windowManager: WindowManager
    private lateinit var controller: VoiceEngineController
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    private var bubbleView: View? = null
    private var panelView: View? = null
    private var bubbleParams: WindowManager.LayoutParams? = null
    private var panelParams: WindowManager.LayoutParams? = null
    private var isExpanded = false

    // Dynamic UI references inside expanded panel
    private var micButtonView: TextView? = null
    private var boostButtonView: TextView? = null
    private var presetContainer: GridLayout? = null
    private var soundContainer: GridLayout? = null
    private var activePresetBadge: TextView? = null
    private var bubbleRingDrawable: GradientDrawable? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        controller = VoiceEngineController.getInstance(this)
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager

        createNotificationChannel()
        startForegroundCompat()

        if (!Settings.canDrawOverlays(this)) {
            controller.setOverlayRunning(false)
            stopSelf()
            return
        }

        setupBubbleView()
        setupPanelView()
        controller.setOverlayRunning(true)

        serviceScope.launch {
            combine(
                controller.activePreset,
                controller.liveVoiceEngine.isLiveMicActive,
                controller.speakerBoostEnabled,
                controller.customClips,
                controller.pictureCards
            ) { preset, liveMic, boostEnabled, clips, cards ->
                OverlayUiState(preset, liveMic, boostEnabled, clips, cards)
            }.collect { state ->
                refreshPanelState(state.preset, state.liveMic, state.boostEnabled, state.clips, state.cards)
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    override fun onDestroy() {
        super.onDestroy()
        controller.setOverlayRunning(false)
        serviceScope.cancel()
        bubbleView?.let { runCatching { windowManager.removeView(it) } }
        panelView?.let { runCatching { windowManager.removeView(it) } }
        bubbleView = null
        panelView = null
    }

    private fun startForegroundCompat() {
        val notification = buildNotification()
        val hasMic = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        val fgType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            if (hasMic) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK or
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            } else {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            }
        } else 0

        ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, fgType)
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.overlay_title),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.overlay_notification_text)
            }
            val nm = getSystemService(NotificationManager::class.java)
            nm?.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, FloatingOverlayService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(getString(R.string.overlay_notification_title))
            .setContentText(getString(R.string.overlay_notification_text))
            .setContentIntent(openIntent)
            .addAction(0, getString(R.string.overlay_stop), stopIntent)
            .setOngoing(true)
            .build()
    }

    private fun overlayWindowType(): Int {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupBubbleView() {
        val sizePx = dp(56)
        val container = FrameLayout(this)
        val bg = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.parseColor("#E60D111C"))
            setStroke(dp(2), Color.parseColor("#00F0FF"))
        }
        bubbleRingDrawable = bg
        container.background = bg
        container.elevation = dp(8).toFloat()

        val icon = ImageView(this).apply {
            setImageResource(android.R.drawable.ic_btn_speak_now)
            setColorFilter(Color.parseColor("#00F0FF"))
            setPadding(dp(13), dp(13), dp(13), dp(13))
            contentDescription = getString(R.string.overlay_title)
        }
        container.addView(icon, FrameLayout.LayoutParams(sizePx, sizePx))

        val params = WindowManager.LayoutParams(
            sizePx,
            sizePx,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(16)
            y = dp(180)
        }

        var initialX = 0
        var initialY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f
        var moved = false

        container.setOnTouchListener { v, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - initialTouchX).toInt()
                    val dy = (event.rawY - initialTouchY).toInt()
                    if (abs(dx) > dp(5) || abs(dy) > dp(5)) {
                        moved = true
                    }
                    params.x = initialX + dx
                    params.y = initialY + dy
                    runCatching { windowManager.updateViewLayout(container, params) }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) {
                        v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                        toggleExpanded(true)
                    } else {
                        val screenWidth = resources.displayMetrics.widthPixels
                        params.x = if (params.x + sizePx / 2 < screenWidth / 2) {
                            dp(12)
                        } else {
                            screenWidth - sizePx - dp(12)
                        }
                        runCatching { windowManager.updateViewLayout(container, params) }
                    }
                    true
                }
                else -> false
            }
        }

        bubbleParams = params
        bubbleView = container
        windowManager.addView(container, params)
    }

    private fun setupPanelView() {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(12), dp(14), dp(12))
            background = GradientDrawable().apply {
                cornerRadius = dp(20).toFloat()
                setColor(Color.parseColor("#F0101624"))
                setStroke(dp(1), Color.parseColor("#00F0FF"))
            }
            visibility = View.GONE
        }

        // Header Row
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val title = TextView(this).apply {
            text = "VOICEMOD"
            setTextColor(Color.parseColor("#00F0FF"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setTypeface(Typeface.DEFAULT_BOLD)
        }
        val presetBadge = TextView(this).apply {
            text = "Girl"
            setTextColor(Color.parseColor("#0A0D14"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
            setTypeface(Typeface.DEFAULT_BOLD)
            setPadding(dp(8), dp(2), dp(8), dp(2))
            background = GradientDrawable().apply {
                cornerRadius = dp(10).toFloat()
                setColor(Color.parseColor("#00F0FF"))
            }
        }
        activePresetBadge = presetBadge

        val spacer = View(this).apply {
            layoutParams = LinearLayout.LayoutParams(0, 1, 1f)
        }

        val minBtn = createIconBadge("—", "#222C42", "#F2F6FF") {
            toggleExpanded(false)
        }
        val closeBtn = createIconBadge("×", "#4A0A26", "#FF4D6D") {
            stopSelf()
        }

        header.addView(title)
        header.addView(SpaceView(dp(8)))
        header.addView(presetBadge)
        header.addView(spacer)
        header.addView(minBtn)
        header.addView(SpaceView(dp(6)))
        header.addView(closeBtn)
        card.addView(header)
        card.addView(SpaceView(dp(10)))

        // Scrollable Body for User Sounds
        val scroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(210)
            )
        }
        val inner = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        val pGrid = GridLayout(this).apply {
            columnCount = 3
            visibility = View.GONE
        }
        presetContainer = pGrid

        val sGrid = GridLayout(this).apply {
            columnCount = 2
        }
        soundContainer = sGrid
        inner.addView(sGrid)

        scroll.addView(inner)
        card.addView(scroll)
        card.addView(SpaceView(dp(8)))

        // Speaker Boost Toggle Button (helps feed loudspeaker audio into game mic)
        val boostBtn = TextView(this).apply {
            text = getString(R.string.speaker_boost_on)
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor("#0A0D14"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            setTypeface(Typeface.DEFAULT_BOLD)
            setPadding(dp(10), dp(7), dp(10), dp(7))
            background = GradientDrawable().apply {
                cornerRadius = dp(10).toFloat()
                setColor(Color.parseColor("#39FF88"))
            }
            setOnClickListener {
                it.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                controller.toggleSpeakerBoost()
            }
        }
        boostButtonView = boostBtn
        card.addView(
            boostBtn,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )
        card.addView(SpaceView(dp(6)))

        // Stop All Sound Button
        val stopAllBtn = TextView(this).apply {
            text = getString(R.string.stop_all_sounds).uppercase()
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor("#F2F6FF"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            setTypeface(Typeface.DEFAULT_BOLD)
            setPadding(dp(10), dp(8), dp(10), dp(8))
            background = GradientDrawable().apply {
                cornerRadius = dp(10).toFloat()
                setColor(Color.parseColor("#2A1525"))
                setStroke(dp(1), Color.parseColor("#FF2A85"))
            }
            setOnClickListener {
                it.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                controller.stopAllSounds()
            }
        }
        card.addView(
            stopAllBtn,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        val params = WindowManager.LayoutParams(
            dp(276),
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.CENTER
        }

        panelParams = params
        panelView = card
        windowManager.addView(card, params)
    }

    private data class OverlayUiState(
        val preset: VoicePresetId,
        val liveMic: Boolean,
        val boostEnabled: Boolean,
        val clips: List<CustomPrankClip>,
        val cards: List<com.example.audio.PictureSoundCard>
    )

    private fun refreshPanelState(
        activePreset: VoicePresetId,
        isLiveMic: Boolean,
        boostEnabled: Boolean,
        customClips: List<CustomPrankClip>,
        pictureCards: List<com.example.audio.PictureSoundCard>
    ) {
        val presetMeta = VoicePresets.byId(activePreset)
        activePresetBadge?.text = getString(presetMeta.nameRes)

        boostButtonView?.apply {
            text = getString(if (boostEnabled) R.string.speaker_boost_on else R.string.speaker_boost_off)
            setTextColor(if (boostEnabled) Color.parseColor("#0A0D14") else Color.parseColor("#B6C2DC"))
            background = GradientDrawable().apply {
                cornerRadius = dp(10).toFloat()
                if (boostEnabled) {
                    setColor(Color.parseColor("#39FF88"))
                } else {
                    setColor(Color.parseColor("#1A2234"))
                    setStroke(dp(1), Color.parseColor("#3A4766"))
                }
            }
        }

        bubbleRingDrawable?.setStroke(
            dp(2),
            if (isLiveMic) Color.parseColor("#FF2A85") else Color.parseColor("#00F0FF")
        )

        micButtonView?.apply {
            text = if (isLiveMic) {
                "● ${getString(R.string.live_mic_stop).uppercase()}"
            } else {
                "🎙 ${getString(R.string.live_mic_start).uppercase()}"
            }
            setTextColor(if (isLiveMic) Color.WHITE else Color.parseColor("#0A0D14"))
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(
                    if (isLiveMic) Color.parseColor("#FF2A85")
                    else Color.parseColor("#39FF88")
                )
            }
        }

        // Populate quick presets (top 6)
        presetContainer?.let { grid ->
            grid.removeAllViews()
            val quickPresets = listOf(
                VoicePresetId.NORMAL,
                VoicePresetId.GIRL,
                VoicePresetId.KID,
                VoicePresetId.MONSTER,
                VoicePresetId.ROBOT,
                VoicePresetId.RADIO
            )
            quickPresets.forEach { presetId ->
                val p = VoicePresets.byId(presetId)
                val selected = presetId == activePreset
                val chip = TextView(this).apply {
                    text = getString(p.nameRes)
                    gravity = Gravity.CENTER
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                    setTypeface(if (selected) Typeface.DEFAULT_BOLD else Typeface.DEFAULT)
                    setTextColor(
                        if (selected) Color.parseColor("#0A0D14")
                        else Color.parseColor("#F2F6FF")
                    )
                    setPadding(dp(6), dp(8), dp(6), dp(8))
                    background = GradientDrawable().apply {
                        cornerRadius = dp(10).toFloat()
                        setColor(
                            if (selected) Color.parseColor("#00F0FF")
                            else Color.parseColor("#1A2234")
                        )
                    }
                    setOnClickListener {
                        it.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                        controller.selectPreset(presetId)
                    }
                }
                val lp = GridLayout.LayoutParams().apply {
                    width = 0
                    columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                    setMargins(dp(3), dp(3), dp(3), dp(3))
                }
                grid.addView(chip, lp)
            }
        }

        // Populate pinned picture cards, custom clips, and prank sound buttons
        soundContainer?.let { grid ->
            grid.removeAllViews()

            val pinnedPictures = pictureCards.filter { it.pinnedToOverlay }.take(4)
            pinnedPictures.forEach { card ->
                val pad = createOverlaySoundPad(card.title, "#FFB800") {
                    controller.playPictureCard(card)
                }
                val lp = GridLayout.LayoutParams().apply {
                    width = 0
                    columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                    setMargins(dp(3), dp(3), dp(3), dp(3))
                }
                grid.addView(pad, lp)
            }

            val pinnedCustom = customClips.filter { it.pinnedToOverlay }.take(4)
            pinnedCustom.forEach { clip ->
                val pad = createOverlaySoundPad(clip.name, "#FF2A85") {
                    controller.playCustomClip(clip)
                }
                val lp = GridLayout.LayoutParams().apply {
                    width = 0
                    columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                    setMargins(dp(3), dp(3), dp(3), dp(3))
                }
                grid.addView(pad, lp)
            }

            BuiltInSounds.all
                .filter { snd ->
                    snd.defaultOverlayPin && pinnedPictures.none { it.builtInSoundId == snd.id }
                }
                .forEach { snd ->
                    val pad = createOverlaySoundPad(getString(snd.nameRes), "#00F0FF") {
                        controller.playBuiltInSound(snd.id)
                    }
                    val lp = GridLayout.LayoutParams().apply {
                        width = 0
                        columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                        setMargins(dp(3), dp(3), dp(3), dp(3))
                    }
                    grid.addView(pad, lp)
                }
        }
    }

    private fun createOverlaySoundPad(
        label: String,
        strokeHex: String,
        onTap: () -> Unit
    ): TextView {
        return TextView(this).apply {
            text = label
            gravity = Gravity.CENTER
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            setTextColor(Color.parseColor("#F2F6FF"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            setTypeface(Typeface.DEFAULT_BOLD)
            setPadding(dp(8), dp(10), dp(8), dp(10))
            background = GradientDrawable().apply {
                cornerRadius = dp(10).toFloat()
                setColor(Color.parseColor("#1B2336"))
                setStroke(dp(1), Color.parseColor(strokeHex))
            }
            setOnClickListener {
                it.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                onTap()
            }
        }
    }

    private fun handleOverlayMicToggle() {
        if (controller.liveVoiceEngine.isLiveMicActive.value) {
            controller.liveVoiceEngine.stopLiveMic()
            return
        }
        val hasMic = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (hasMic) {
            controller.liveVoiceEngine.startLiveMic()
        } else {
            val openApp = Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            startActivity(openApp)
            toggleExpanded(false)
        }
    }

    private fun toggleExpanded(expand: Boolean) {
        isExpanded = expand
        bubbleView?.visibility = if (expand) View.GONE else View.VISIBLE
        panelView?.visibility = if (expand) View.VISIBLE else View.GONE
    }

    private fun createIconBadge(
        symbol: String,
        bgHex: String,
        fgHex: String,
        onClick: () -> Unit
    ): TextView {
        return TextView(this).apply {
            text = symbol
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor(fgHex))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setTypeface(Typeface.DEFAULT_BOLD)
            width = dp(30)
            height = dp(30)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor(bgHex))
            }
            setOnClickListener { onClick() }
        }
    }

    private fun SpaceView(sizePx: Int): View {
        return View(this).apply {
            layoutParams = LinearLayout.LayoutParams(sizePx, sizePx)
        }
    }

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            resources.displayMetrics
        ).toInt()
}
