package com.upakar.popo

import android.graphics.Canvas
import android.os.Handler
import android.os.HandlerThread
import android.view.Choreographer
import android.view.SurfaceHolder

class GameLoop(
    private val surfaceHolder: SurfaceHolder,
    private val onUpdate: (deltaSec: Float) -> Unit,
    private val onDraw: (Canvas) -> Unit
) {
    @Volatile private var running = false
    private var handlerThread: HandlerThread? = null
    private var handler: Handler? = null
    private var choreographer: Choreographer? = null
    private var lastFrameTimeNanos = 0L

    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (!running) return

            if (lastFrameTimeNanos == 0L) lastFrameTimeNanos = frameTimeNanos
            var deltaSec = (frameTimeNanos - lastFrameTimeNanos) / 1_000_000_000f
            lastFrameTimeNanos = frameTimeNanos
            if (deltaSec > 0.05f) deltaSec = 0.05f

            onUpdate(deltaSec)

            if (!running) return

            var canvas: Canvas? = null
            try {
                canvas = surfaceHolder.lockCanvas()
                if (canvas != null) {
                    synchronized(surfaceHolder) {
                        onDraw(canvas)
                    }
                }
            } catch (_: Exception) {
            } finally {
                canvas?.let {
                    try {
                        surfaceHolder.unlockCanvasAndPost(it)
                    } catch (_: Exception) {
                    }
                }
            }

            choreographer?.postFrameCallback(this)
        }
    }

    fun start() {
        if (running) return
        running = true
        lastFrameTimeNanos = 0L
        handlerThread = HandlerThread("FallingRodsGameLoop").also { it.start() }
        handler = Handler(handlerThread!!.looper)
        handler?.post {
            choreographer = Choreographer.getInstance()
            choreographer?.postFrameCallback(frameCallback)
        }
    }

    fun stop() {
        running = false
        val thread = handlerThread
        val h = handler
        val c = choreographer
        if (h != null && c != null) {
            h.post { c.removeFrameCallback(frameCallback) }
        }
        handlerThread = null
        handler = null
        choreographer = null
        if (thread != null) {
            try {
                thread.quitSafely()
                thread.join(500)   // wait up to 500ms for the thread to finish
            } catch (_: InterruptedException) {
                Thread.currentThread().interrupt()
            }
        }
    }

    val isRunning: Boolean get() = running
}
