package com.example.engine

import android.content.Context
import android.opengl.GLSurfaceView
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlin.math.hypot

class AnatomyGlSurfaceView(
    context: Context,
    val renderer: AnatomyRenderer
) : GLSurfaceView(context) {

    private var prevX = 0f
    private var prevY = 0f
    private var downX = 0f
    private var downY = 0f
    private var totalDrag = 0f
    private var isScaling = false

    private val scaleDetector = ScaleGestureDetector(
        context,
        object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScale(detector: ScaleGestureDetector): Boolean {
                renderer.zoomBy(detector.scaleFactor)
                return true
            }
        }
    )

    init {
        setEGLContextClientVersion(2)
        setEGLConfigChooser(8, 8, 8, 8, 16, 0)
        setRenderer(renderer)
        renderMode = RENDERMODE_CONTINUOUSLY
        preserveEGLContextOnPause = true
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        scaleDetector.onTouchEvent(event)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                prevX = event.x
                prevY = event.y
                downX = event.x
                downY = event.y
                totalDrag = 0f
                isScaling = false
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                isScaling = true
            }
            MotionEvent.ACTION_MOVE -> {
                if (!isScaling && !scaleDetector.isInProgress) {
                    val dx = event.x - prevX
                    val dy = event.y - prevY
                    totalDrag += hypot(dx, dy)
                    renderer.orbitBy(dx, dy)
                }
                prevX = event.x
                prevY = event.y
            }
            MotionEvent.ACTION_UP -> {
                if (!isScaling && totalDrag < 18f) {
                    val tapX = downX
                    val tapY = downY
                    queueEvent { renderer.handleTap(tapX, tapY) }
                }
                isScaling = false
                performClick()
            }
            MotionEvent.ACTION_POINTER_UP -> {
                if (event.pointerCount <= 2) {
                    isScaling = false
                    prevX = event.x
                    prevY = event.y
                }
            }
        }
        return true
    }

    override fun performClick(): Boolean {
        return super.performClick()
    }
}

@Composable
fun AnatomyViewport(
    renderInput: SceneRenderInput,
    onProjectionUpdate: (SceneProjectionState) -> Unit,
    onMuscleTap: (String?) -> Unit,
    modifier: Modifier = Modifier
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val renderer = remember {
        AnatomyRenderer(
            onProjectionUpdate = onProjectionUpdate,
            onMuscleTap = onMuscleTap
        )
    }
    renderer.updateInput(renderInput)

    val viewHolder = remember { arrayOfNulls<AnatomyGlSurfaceView>(1) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> viewHolder[0]?.onResume()
                Lifecycle.Event.ON_PAUSE -> viewHolder[0]?.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            viewHolder[0]?.onPause()
        }
    }

    AndroidView(
        factory = { ctx ->
            AnatomyGlSurfaceView(ctx, renderer).also { viewHolder[0] = it }
        },
        update = { glView ->
            glView.renderer.updateInput(renderInput)
        },
        modifier = modifier
    )
}
