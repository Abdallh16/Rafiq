package com.rafiq.app.ui.map

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.os.Handler
import android.os.Looper
import android.text.Layout
import android.text.TextUtils
import android.text.StaticLayout
import android.text.TextPaint
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import com.google.android.material.color.MaterialColors
import com.rafiq.app.R
import com.rafiq.app.data.Connection
import com.rafiq.app.data.Node
import com.rafiq.app.data.NodeType
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.min

/**
 * The curriculum map: a real interactive canvas. Nodes are drawn, dragged, selected and
 * linked here; positions are written back to the database by the fragment.
 */
class NodeMapView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    var onNodeTap: ((Node) -> Unit)? = null
    var onNodeLongPress: ((Node, Float, Float) -> Unit)? = null
    var onEmptyDoubleTap: ((Float, Float) -> Unit)? = null
    var onNodeMoved: ((Node) -> Unit)? = null
    var onLinkToggle: ((Node, Node) -> Unit)? = null
    var onViewportChanged: (() -> Unit)? = null

    private var nodes: List<Node> = emptyList()
    private var connections: List<Connection> = emptyList()
    private val byId = HashMap<Long, Node>()
    private val layouts = HashMap<Long, StaticLayout>()
    private val highlighted = HashSet<Long>()

    private var scale = 1f
    private var tx = 0f
    private var ty = 0f

    private val density = resources.displayMetrics.density
    private val nodeW = 158f * density
    private val nodeH = 66f * density

    private val surface = MaterialColors.getColor(this, com.google.android.material.R.attr.colorSurfaceContainerHigh, Color.DKGRAY)
    private val onSurface = MaterialColors.getColor(this, com.google.android.material.R.attr.colorOnSurface, Color.WHITE)
    private val onSurfaceVariant = MaterialColors.getColor(this, com.google.android.material.R.attr.colorOnSurfaceVariant, Color.GRAY)
    private val primary = MaterialColors.getColor(this, com.google.android.material.R.attr.colorPrimary, Color.CYAN)
    private val outline = MaterialColors.getColor(this, com.google.android.material.R.attr.colorOutline, Color.GRAY)

    private val nodePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val edgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f * density
        color = onSurfaceVariant
    }
    private val arrowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = onSurfaceVariant }
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = outline; alpha = 70 }
    private val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = onSurface
        textSize = 13.5f * density
    }
    private val badgePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = onSurfaceVariant
        textSize = 10f * density
    }

    private val rect = RectF()
    private val path = Path()
    private val scaleDetector = ScaleGestureDetector(context, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
        override fun onScale(detector: ScaleGestureDetector): Boolean {
            val factor = detector.scaleFactor
            val newScale = (scale * factor).coerceIn(MIN_SCALE, MAX_SCALE)
            val applied = newScale / scale
            tx = detector.focusX - (detector.focusX - tx) * applied
            ty = detector.focusY - (detector.focusY - ty) * applied
            scale = newScale
            invalidate()
            return true
        }
    })

    private val handler = Handler(Looper.getMainLooper())
    private var longPressFired = false
    private var downX = 0f
    private var downY = 0f
    private var lastX = 0f
    private var lastY = 0f
    private var dragging: Node? = null
    private var moved = false
    private var multiTouch = false
    private var lastTapTime = 0L
    private var lastTapX = 0f
    private var lastTapY = 0f

    var connectMode: Boolean = false
        set(value) {
            field = value
            invalidate()
        }

    var pendingSource: Node? = null
        set(value) {
            field = value
            invalidate()
        }

    private val longPressRunnable = Runnable {
        val node = hitTest(downX, downY)
        if (node != null) {
            longPressFired = true
            dragging = null
            performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS)
            onNodeLongPress?.invoke(node, downX, downY)
        }
    }

    init {
        isClickable = true
        isFocusable = true
    }

    fun setData(newNodes: List<Node>, newConnections: List<Connection>, fit: Boolean) {
        nodes = newNodes
        connections = newConnections
        byId.clear()
        newNodes.forEach { byId[it.id] = it }
        layouts.clear()
        if (fit) fitToContent()
        invalidate()
    }

    fun setHighlight(ids: Set<Long>) {
        highlighted.clear()
        highlighted.addAll(ids)
        invalidate()
    }

    fun clearHighlight() {
        highlighted.clear()
        invalidate()
    }

    fun centerOn(node: Node) {
        tx = width / 2f - node.x * scale
        ty = height / 2f - node.y * scale
        invalidate()
        onViewportChanged?.invoke()
    }

    fun viewportCenterWorld(): Pair<Float, Float> =
        (width / 2f - tx) / scale to (height / 2f - ty) / scale

    fun fitToContent() {
        if (nodes.isEmpty() || width == 0) {
            scale = 1f
            tx = width / 2f
            ty = height / 3f
            return
        }
        var minX = Float.MAX_VALUE
        var minY = Float.MAX_VALUE
        var maxX = -Float.MAX_VALUE
        var maxY = -Float.MAX_VALUE
        for (n in nodes) {
            minX = min(minX, n.x - nodeW / 2f)
            maxX = maxOf(maxX, n.x + nodeW / 2f)
            minY = min(minY, n.y - nodeH / 2f)
            maxY = maxOf(maxY, n.y + nodeH / 2f)
        }
        val padding = 48f * density
        val contentW = (maxX - minX) + padding * 2
        val contentH = (maxY - minY) + padding * 2
        val sx = width / contentW
        val sy = height / contentH
        scale = min(sx, sy).coerceIn(MIN_SCALE, 1.2f)
        val cx = (minX + maxX) / 2f
        val cy = (minY + maxY) / 2f
        tx = width / 2f - cx * scale
        ty = height / 2f - cy * scale
        onViewportChanged?.invoke()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (oldw == 0) fitToContent()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        drawGrid(canvas)

        canvas.save()
        canvas.translate(tx, ty)
        canvas.scale(scale, scale)

        val visible = RectF(
            -tx / scale - nodeW, -ty / scale - nodeH,
            (width - tx) / scale + nodeW, (height - ty) / scale + nodeH
        )

        drawConnections(canvas)
        for (node in nodes) {
            if (node.x + nodeW / 2f < visible.left || node.x - nodeW / 2f > visible.right) continue
            if (node.y + nodeH / 2f < visible.top || node.y - nodeH / 2f > visible.bottom) continue
            drawNode(canvas, node)
        }
        canvas.restore()
    }

    private fun drawGrid(canvas: Canvas) {
        val step = 56f * density
        val startX = tx % (step * scale)
        val startY = ty % (step * scale)
        var x = startX
        while (x < width) {
            var y = startY
            while (y < height) {
                canvas.drawCircle(x, y, 1.2f * density, dotPaint)
                y += step * scale
            }
            x += step * scale
        }
    }

    private fun drawConnections(canvas: Canvas) {
        for (c in connections) {
            val from = byId[c.fromNode] ?: continue
            val to = byId[c.toNode] ?: continue
            val startX = from.x + if (to.x > from.x) nodeW / 2f else -nodeW / 2f
            val endX = to.x + if (to.x > from.x) -nodeW / 2f else nodeW / 2f
            val dx = abs(endX - startX).coerceAtLeast(40f * density) * if (to.x > from.x) 1f else -1f
            path.reset()
            path.moveTo(startX, from.y)
            path.cubicTo(startX + dx / 2f, from.y, endX - dx / 2f, to.y, endX, to.y)
            canvas.drawPath(path, edgePaint)

            val angle = if (to.x > from.x) 0f else 180f
            canvas.save()
            canvas.translate(endX, to.y)
            canvas.rotate(angle)
            path.reset()
            path.moveTo(0f, 0f)
            path.lineTo(-7f * density, -4.5f * density)
            path.lineTo(-7f * density, 4.5f * density)
            path.close()
            canvas.drawPath(path, arrowPaint)
            canvas.restore()
        }
    }

    private fun drawNode(canvas: Canvas, node: Node) {
        rect.set(node.x - nodeW / 2f, node.y - nodeH / 2f, node.x + nodeW / 2f, node.y + nodeH / 2f)

        val selected = pendingSource?.id == node.id
        val typeColor = context.getColor(NodeType.from(node.type).colorRes)

        nodePaint.color = surface
        val radius = 12f * density
        canvas.drawRoundRect(rect, radius, radius, nodePaint)

        strokePaint.strokeWidth = if (selected) 3.5f * density else 1.5f * density
        strokePaint.color = when {
            selected -> primary
            highlighted.contains(node.id) -> primary
            else -> typeColor
        }
        canvas.drawRoundRect(rect, radius, radius, strokePaint)

        // type stripe
        nodePaint.color = typeColor
        val stripe = RectF(rect.left + 10f * density, rect.top + 9f * density, rect.left + 16f * density, rect.bottom - 9f * density)
        canvas.drawRoundRect(stripe, 3f * density, 3f * density, nodePaint)

        val textLeft = rect.left + 24f * density
        val textWidth = (nodeW - 36f * density).toInt()

        badgePaint.color = typeColor
        canvas.drawText(NodeType.from(node.type).label, textLeft, rect.top + 17f * density, badgePaint)

        val layout = layouts.getOrPut(node.id) {
            StaticLayout.Builder
                .obtain(node.title, 0, node.title.length, textPaint, textWidth)
                .setMaxLines(2)
                .setEllipsize(TextUtils.TruncateAt.END)
                .build()
        }
        canvas.save()
        canvas.translate(textLeft, rect.top + 24f * density)
        layout.draw(canvas)
        canvas.restore()

        if (node.content.isNotEmpty()) {
            val contentLayout = layouts.getOrPut(node.id * 1_000_003L) {
                StaticLayout.Builder
                    .obtain(node.content, 0, node.content.length, badgePaint, textWidth)
                    .setMaxLines(1)
                    .setEllipsize(TextUtils.TruncateAt.END)
                    .build()
            }
            canvas.save()
            canvas.translate(textLeft, rect.bottom - 18f * density)
            contentLayout.draw(canvas)
            canvas.restore()
        }
    }

    private fun hitTest(sx: Float, sy: Float): Node? {
        val wx = (sx - tx) / scale
        val wy = (sy - ty) / scale
        for (node in nodes.asReversed()) {
            if (wx >= node.x - nodeW / 2f && wx <= node.x + nodeW / 2f &&
                wy >= node.y - nodeH / 2f && wy <= node.y + nodeH / 2f
            ) {
                return node
            }
        }
        return null
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        scaleDetector.onTouchEvent(event)

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.x
                downY = event.y
                lastX = event.x
                lastY = event.y
                moved = false
                multiTouch = false
                longPressFired = false
                dragging = hitTest(event.x, event.y)
                handler.postDelayed(longPressRunnable, 500)
            }

            MotionEvent.ACTION_POINTER_DOWN -> {
                multiTouch = true
                dragging = null
                handler.removeCallbacks(longPressRunnable)
            }

            MotionEvent.ACTION_MOVE -> {
                if (multiTouch) return true
                val dx = event.x - lastX
                val dy = event.y - lastY
                if (hypot(event.x - downX, event.y - downY) > 12f * density) moved = true
                if (moved && !longPressFired) handler.removeCallbacks(longPressRunnable)

                val node = dragging
                if (node != null && moved && !longPressFired) {
                    node.x += dx / scale
                    node.y += dy / scale
                    layouts.remove(node.id)
                    invalidate()
                } else if (dragging == null) {
                    tx += dx
                    ty += dy
                    invalidate()
                }
                lastX = event.x
                lastY = event.y
            }

            MotionEvent.ACTION_UP -> {
                handler.removeCallbacks(longPressRunnable)
                val node = dragging
                if (node != null && moved && !longPressFired) {
                    onNodeMoved?.invoke(node)
                } else if (!moved && !multiTouch) {
                    handleTap(event.x, event.y)
                } else if (!moved && multiTouch) {
                    // a two-finger tap is ignored
                }
                dragging = null
                performClick()
            }

            MotionEvent.ACTION_CANCEL -> {
                handler.removeCallbacks(longPressRunnable)
                dragging = null
            }
        }
        return true
    }

    private fun handleTap(x: Float, y: Float) {
        val node = hitTest(x, y)
        val now = System.currentTimeMillis()
        val isDoubleTap = now - lastTapTime < 280 && hypot(x - lastTapX, y - lastTapY) < 48f * density
        lastTapTime = now
        lastTapX = x
        lastTapY = y

        if (node != null) {
            if (connectMode && pendingSource != null && pendingSource?.id != node.id) {
                onLinkToggle?.invoke(pendingSource!!, node)
                return
            }
            if (connectMode) pendingSource = node
            onNodeTap?.invoke(node)
            return
        }

        if (isDoubleTap) {
            val wx = (x - tx) / scale
            val wy = (y - ty) / scale
            onEmptyDoubleTap?.invoke(wx, wy)
            lastTapTime = 0
        } else {
            pendingSource = null
            invalidate()
        }
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    companion object {
        private const val MIN_SCALE = 0.3f
        private const val MAX_SCALE = 2.4f
    }
}
