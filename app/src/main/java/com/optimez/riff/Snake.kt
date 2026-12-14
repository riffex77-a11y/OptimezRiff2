package com.optimez.riff

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.os.SystemClock
import android.view.View
import android.widget.FrameLayout
import android.widget.VideoView

/**
 * SnakeOrb menggantikan visual maskot NOVA dengan video ular tanpa suara.
 * Video ular diputar tanpa suara, berulang, dengan indikator progres optimasi di atasnya.
 */
class SnakeOrb(c: Context, private val accent: Int) : FrameLayout(c) {
    companion object {
        const val IDLE = 0
        const val RUN = 1
        const val DONE = 2
        private val OK = Color.parseColor("#3DDC97")
    }

    private val video = VideoView(c)
    private val overlay = ProgressOverlay(c)
    private var videoRequested = false

    var state = IDLE
        set(value) {
            if (field != value) {
                field = value
                if (value == RUN) overlay.reset()
            }
            overlay.invalidate()
        }

    var target = 0f
        set(value) { field = value.coerceIn(0f, 1f); overlay.invalidate() }

    var score = -1
        set(value) { field = value; overlay.invalidate() }

    var scoreColor = Color.WHITE
        set(value) { field = value; overlay.invalidate() }

    init {
        setBackgroundColor(Color.BLACK)
        clipChildren = true
        clipToPadding = true
        video.apply {
            setBackgroundColor(Color.BLACK)
            setOnPreparedListener { mp ->
                mp.isLooping = true
                mp.setVolume(0f, 0f)
                start()
            }
            setOnErrorListener { _, _, _ -> true }
        }
        addView(video, LayoutParams(-1, -1))
        addView(overlay, LayoutParams(-1, -1))
        startVideo()
    }

    private fun startVideo() {
        if (videoRequested) return
        videoRequested = true
        try {
            video.setVideoURI(Uri.parse("android.resource://${context.packageName}/${R.raw.snake_loop}"))
        } catch (_: Throwable) { videoRequested = false }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (!video.isPlaying) startVideo()
    }

    override fun onDetachedFromWindow() {
        try { video.stopPlayback() } catch (_: Throwable) { }
        videoRequested = false
        super.onDetachedFromWindow()
    }

    private inner class ProgressOverlay(ctx: Context) : View(ctx) {
        private val d = resources.displayMetrics.density
        private val sp = resources.displayMetrics.scaledDensity
        private val track = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3.5f * d
            color = Color.argb(135, 110, 115, 125)
        }
        private val arc = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3.5f * d
            strokeCap = Paint.Cap.ROUND
        }
        private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textAlign = Paint.Align.CENTER
            typeface = Typeface.DEFAULT_BOLD
            setShadowLayer(5f * d, 0f, 1f * d, Color.BLACK)
        }
        private val sub = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create("monospace", Typeface.BOLD)
            setShadowLayer(4f * d, 0f, 1f * d, Color.BLACK)
        }
        private val bounds = RectF()
        private var shown = 0f
        private var last = 0L

        fun reset() { shown = 0f; last = 0L; invalidate() }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat()
            val h = height.toFloat()
            val cx = w / 2f
            val cy = h / 2f
            val radius = minOf(w, h) * 0.46f
            val now = SystemClock.uptimeMillis()
            val dt = if (last == 0L) 0.016f else ((now - last) / 1000f).coerceIn(0f, 0.05f)
            last = now
            val goal = when (state) {
                RUN -> target
                DONE -> 1f
                else -> if (score >= 0) score / 100f else 0f
            }
            shown += (goal - shown) * (dt * 5f).coerceAtMost(1f)
            bounds.set(cx - radius, cy - radius, cx + radius, cy + radius)
            canvas.drawArc(bounds, 0f, 360f, false, track)
            arc.color = if (state == DONE) OK else if (state == IDLE && score >= 0) scoreColor else accent
            canvas.drawArc(bounds, -90f, shown * 360f, false, arc)

            if (state == RUN) {
                text.textSize = 23f * sp
                canvas.drawText("${(shown * 100f).toInt()}%", cx, cy + 7f * d, text)
                sub.textSize = 8f * sp
                canvas.drawText(if (target < 0.13f) "SCANNING" else "OPTIMIZING", cx, cy + 25f * d, sub)
                postInvalidateOnAnimation()
            } else if (state == DONE) {
                text.textSize = 17f * sp
                canvas.drawText("SIAP", cx, cy + 7f * d, text)
            } else if (score >= 0) {
                text.textSize = 22f * sp
                canvas.drawText(score.toString(), cx, cy + 7f * d, text)
                sub.textSize = 8f * sp
                canvas.drawText("PERFORMA", cx, cy + 25f * d, sub)
            }
        }
    }
}
