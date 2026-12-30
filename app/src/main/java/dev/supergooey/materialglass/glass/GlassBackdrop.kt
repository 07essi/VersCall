package dev.supergooey.materialglass.glass

import android.graphics.RenderEffect
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.ui.graphics.GraphicsContext
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import kotlin.math.ceil

/**
 * Where glass gets the pixels behind it: the seam between "what's behind the
 * glass" and the glass shader.
 *
 * Today the only implementation is [CapturedGlassBackdrop], which records the
 * scope's content into a layer and samples that. Android 17's
 * `RenderNode.setBackdropRenderEffect` (SDK 37.2+) would slot in here as a
 * native implementation: [drawScopeContent] just draws the content, and each
 * [Surface] is a RenderNode positioned at its bounds whose backdrop effect is
 * the glass effect, filtering whatever the window has already drawn there.
 */
internal interface GlassBackdrop {
    /** Draws the scope's content, capturing it if this backdrop needs to. */
    fun ContentDrawScope.drawScopeContent(staticBackdropKey: Any?, forceRefresh: Boolean = false)

    /** Creates a surface that draws one glass batch. */
    fun createSurface(): Surface

    fun release()

    interface Surface {
        /**
         * Draws the backdrop under [bounds] (scope pixels), filtered through
         * [effect]. The effect's coordinates are local to [bounds]' top-left.
         */
        fun DrawScope.draw(bounds: IntRect, effect: RenderEffect)

        fun release()
    }
}

internal fun createGlassBackdrop(graphicsContext: GraphicsContext): GlassBackdrop =
    CapturedGlassBackdrop(graphicsContext)

/**
 * Records the scope's content into a layer (drawing it to screen as well) and
 * has each surface replay the part of that layer under its bounds through the
 * glass effect.
 */
private class CapturedGlassBackdrop(
    private val graphicsContext: GraphicsContext,
) : GlassBackdrop {
    private val contentLayer = graphicsContext.createGraphicsLayer()
    private var recorded = false
    private var lastKey: Any? = null
    private var lastSize: IntSize = IntSize.Zero

    override fun ContentDrawScope.drawScopeContent(staticBackdropKey: Any?, forceRefresh: Boolean) {
        val currentSize = IntSize(ceil(size.width).toInt(), ceil(size.height).toInt())
        val canReuse = !forceRefresh &&
            staticBackdropKey != null &&
            recorded &&
            lastKey == staticBackdropKey &&
            lastSize == currentSize
        if (!canReuse) {
            contentLayer.record { this@drawScopeContent.drawContent() }
            recorded = true
            lastKey = staticBackdropKey
            lastSize = currentSize
        }
        drawLayer(contentLayer)
    }

    override fun createSurface(): GlassBackdrop.Surface = object : GlassBackdrop.Surface {
        private val layer = graphicsContext.createGraphicsLayer()
        private var lastEffect: RenderEffect? = null

        @RequiresApi(Build.VERSION_CODES.S)
        override fun DrawScope.draw(bounds: IntRect, effect: RenderEffect) {
            val left = bounds.left.toFloat()
            val top = bounds.top.toFloat()
            layer.record(size = bounds.size) {
                translate(-left, -top) { drawLayer(contentLayer) }
            }
            if (effect !== lastEffect) {
                lastEffect = effect
                layer.renderEffect = effect.asComposeRenderEffect()
            }
            translate(left, top) { drawLayer(layer) }
        }

        override fun release() {
            lastEffect = null
            graphicsContext.releaseGraphicsLayer(layer)
        }
    }

    override fun release() = graphicsContext.releaseGraphicsLayer(contentLayer)
}
