package com.stickclasharena.ui.design

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.g2d.BitmapFont
import com.badlogic.gdx.graphics.g2d.freetype.FreeTypeFontGenerator
import kotlin.math.pow

/**
 * Visual design tokens tuned to match Stick Clash Arena's arcade cartoon aesthetic.
 */
object DesignTokens {
    object Colors {
        val bgTop = Color.valueOf("#1866B8")
        val bgBottom = Color.valueOf("#0A356B")
        val topBar = Color.valueOf("#0D4C8F")
        val navyOutline = Color.valueOf("#0A1526")
        val pillBg = Color.valueOf("#0D1B33")
        val cardBody = Color.valueOf("#5496E8")
        val textWhite = Color.WHITE.cpy()
        val textMuted = Color.valueOf("#B8CCE6")

        val tileBlue = Color.valueOf("#2688F5")
        val tileGreen = Color.valueOf("#42C438")
        val tileYellow = Color.valueOf("#F2C21B")
        val tileRed = Color.valueOf("#C93A2B")
        val tileOrange = Color.valueOf("#ED7628")
        val tileSlate = Color.valueOf("#28374E")
        val badgeNew = Color.valueOf("#E53935")
        val badgeHex = Color.valueOf("#26A6F5")

        fun bevelFor(base: Color): Color = Color(
            (base.r * 0.60f).coerceIn(0f, 1f),
            (base.g * 0.60f).coerceIn(0f, 1f),
            (base.b * 0.60f).coerceIn(0f, 1f),
            base.a
        )

        fun highlightFor(base: Color): Color = Color(
            (base.r * 1.18f + 0.06f).coerceIn(0f, 1f),
            (base.g * 1.18f + 0.06f).coerceIn(0f, 1f),
            (base.b * 1.18f + 0.06f).coerceIn(0f, 1f),
            base.a
        )
    }

    object Radii {
        const val buttonDp = 14f
        const val cardDp = 12f
        const val pillDp = 20f
    }

    object Spacing {
        const val xs = 4f
        const val sm = 8f
        const val md = 12f
        const val lg = 16f
        const val xl = 24f
        const val xxl = 32f
    }

    object Elevation {
        const val bevelDepthDp = 6f
        const val pressOffsetDp = 4f
        const val pressScale = 0.96f
        const val topBarShadowDp = 5f
    }

    object Motion {
        const val transitionSeconds = 0.22f
        const val pressSeconds = 0.08f
        const val idleBobAmplitudeDp = 1.6f
        const val idleBobSpeed = 2.2f

        fun easeOutCubic(t: Float): Float {
            val c = t.coerceIn(0f, 1f)
            return 1f - (1f - c).pow(3)
        }
    }
}

class DesignFonts(density: Float) {
    val small: BitmapFont
    val body: BitmapFont
    val title: BitmapFont
    val big: BitmapFont

    init {
        val fontFile = if (Gdx.files.internal("fonts/LilitaOne-Regular.ttf").exists()) {
            Gdx.files.internal("fonts/LilitaOne-Regular.ttf")
        } else {
            Gdx.files.internal("fonts/GameBold.ttf")
        }
        val generator = FreeTypeFontGenerator(fontFile)
        small = generate(generator, (14f * density).toInt(), 2f)
        body = generate(generator, (18f * density).toInt(), 2.5f)
        title = generate(generator, (24f * density).toInt(), 3f)
        big = generate(generator, (34f * density).toInt(), 3.5f)
        generator.dispose()
    }

    private fun generate(gen: FreeTypeFontGenerator, sizePx: Int, outlinePx: Float): BitmapFont {
        val param = FreeTypeFontGenerator.FreeTypeFontParameter().apply {
            size = sizePx.coerceAtLeast(12)
            color = Color.WHITE
            borderWidth = outlinePx
            borderColor = DesignTokens.Colors.navyOutline
            shadowOffsetX = 2
            shadowOffsetY = 2
            shadowColor = Color(0f, 0f, 0f, 0.45f)
        }
        return gen.generateFont(param)
    }

    fun dispose() {
        small.dispose()
        body.dispose()
        title.dispose()
        big.dispose()
    }
}
