/*
 * Catroid: An on-device visual programming system for Android devices
 * Copyright (C) 2010-2026 The Catrobat Team
 * (<http://developer.catrobat.org/credits>)
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Affero General Public License as
 * published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version.
 *
 * An additional term exception under section 7 of the GNU Affero
 * General Public License, version 3, is available at
 * http://developer.catrobat.org/license_additional_term
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU Affero General Public License for more details.
 *
 * You should have received a copy of the GNU Affero General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

package org.catrobat.catroid.ui.paint.brush

import android.graphics.Paint
import androidx.annotation.StringRes
import org.catrobat.catroid.R

enum class BrushGroup(@StringRes val title: Int) {
    BASIC(R.string.brush_group_basic),
    SKETCH(R.string.brush_group_sketch),
    INK(R.string.brush_group_ink),
    PAINT(R.string.brush_group_paint),
    AIR(R.string.brush_group_air),
    LIGHT(R.string.brush_group_light),
    NATURE(R.string.brush_group_nature),
    PATTERN(R.string.brush_group_pattern),
    STAMP(R.string.brush_group_stamp)
}

/** A brush of Next Paint. The [id] is saved in images, it must stay the same. */
class Brush(
    val id: String,
    @StringRes val title: Int,
    val group: BrushGroup,
    val passes: List<BrushPass>,
    val opacity: Float = 1f,
    val grain: Grain? = null,
    /** How far the stroke goes to each side, in stroke widths. */
    val reach: Float = 1f
) {
    constructor(
        id: String,
        @StringRes title: Int,
        group: BrushGroup,
        pass: BrushPass,
        opacity: Float = 1f,
        grain: Grain? = null,
        reach: Float = 1f
    ) : this(id, title, group, listOf(pass), opacity, grain, reach)
}

object Brushes {
    /** The brush of the paint editor library, its strokes are normal paths. */
    val pen = Brush(
        "pen", R.string.brush_pen, BrushGroup.BASIC, Dabs(Tips.round, 0.04f)
    )

    private val basic = listOf(
        pen,
        Brush(
            "fineliner", R.string.brush_fineliner, BrushGroup.BASIC,
            Dabs(Tips.round, 0.04f, scale = 0.3f)
        ),
        Brush(
            "ballpoint", R.string.brush_ballpoint, BrushGroup.BASIC,
            Dabs(Tips.round, 0.04f, scale = 0.26f, scaleChange = 0.3f, fastThin = 0.35f,
                alpha = 0.75f, alphaChange = 0.6f),
            opacity = 0.95f
        ),
        Brush(
            "felt_tip", R.string.brush_felt_tip, BrushGroup.BASIC,
            Dabs(Tips.square, 0.04f, scale = 0.8f, follow = true, taperOut = 0.5f), opacity = 0.9f
        ),
        Brush(
            "marker", R.string.brush_marker, BrushGroup.BASIC,
            Dabs(Tips.square, 0.04f, scale = 1.1f, aspect = 0.4f, angle = -60f), opacity = 0.8f
        ),
        Brush(
            "highlighter", R.string.brush_highlighter, BrushGroup.BASIC,
            Dabs(Tips.pixel, 0.04f, scale = 1.5f, aspect = 0.35f, angle = 90f), opacity = 0.4f
        )
    )

    private val sketch = listOf(
        Brush(
            "pencil", R.string.brush_pencil, BrushGroup.SKETCH,
            Dabs(Tips.rough, 0.06f, scale = 0.42f, turn = 180f, scaleChange = 0.25f,
                fastThin = 0.2f, alpha = 0.8f, alphaChange = 0.6f),
            opacity = 0.9f, grain = Grains.paper
        ),
        Brush(
            "mechanical_pencil", R.string.brush_mechanical_pencil, BrushGroup.SKETCH,
            Dabs(Tips.rough, 0.04f, scale = 0.2f, turn = 180f, alpha = 0.9f, alphaChange = 0.4f),
            opacity = 0.9f, grain = Grains.paper
        ),
        Brush(
            "soft_pencil", R.string.brush_soft_pencil, BrushGroup.SKETCH,
            Dabs(Tips.dust, 0.07f, scale = 1.1f, turn = 180f, alpha = 0.7f),
            grain = Grains.paper
        ),
        Brush(
            "graphite", R.string.brush_graphite, BrushGroup.SKETCH,
            Dabs(Tips.stick, 0.07f, scale = 1.3f, aspect = 0.35f, angle = -35f, turn = 6f,
                alpha = 0.35f),
            opacity = 0.85f, grain = Grains.paper
        ),
        Brush(
            "charcoal", R.string.brush_charcoal, BrushGroup.SKETCH,
            Dabs(Tips.rough, 0.1f, scale = 1.15f, turn = 180f, scaleChange = 0.3f, scatter = 0.08f,
                alpha = 0.6f, alphaChange = 0.5f),
            grain = Grains.rough
        ),
        Brush(
            "chalk", R.string.brush_chalk, BrushGroup.SKETCH,
            Dabs(Tips.stick, 0.08f, turn = 20f, scatter = 0.05f, alpha = 0.85f),
            opacity = 0.95f, grain = Grains.rough
        ),
        Brush(
            "crayon", R.string.brush_crayon, BrushGroup.SKETCH,
            Dabs(Tips.rough, 0.08f, turn = 180f, scaleChange = 0.15f, alpha = 0.9f,
                tint = Tint(light = 0.08f)),
            grain = Grains.wax
        ),
        Brush(
            "pastel", R.string.brush_pastel, BrushGroup.SKETCH,
            Dabs(Tips.cloud, 0.08f, scale = 1.5f, turn = 180f, alpha = 0.55f,
                tint = Tint(light = 0.12f)),
            grain = Grains.wax
        )
    )

    private val ink = listOf(
        Brush(
            "ink_pen", R.string.brush_ink_pen, BrushGroup.INK,
            Dabs(Tips.round, 0.03f, scale = 0.7f, fastThin = 0.7f, taperOut = 1.5f)
        ),
        Brush(
            "comic", R.string.brush_comic, BrushGroup.INK,
            Dabs(Tips.round, 0.03f, taperIn = 5f, taperOut = 5f)
        ),
        Brush(
            "brush_pen", R.string.brush_brush_pen, BrushGroup.INK,
            Dabs(Tips.round, 0.03f, scale = 1.3f, aspect = 0.75f, angle = -50f, fastThin = 0.75f,
                taperIn = 1.2f, taperOut = 3f)
        ),
        Brush(
            "calligraphy", R.string.brush_calligraphy, BrushGroup.INK,
            Dabs(Tips.square, 0.025f, scale = 1.2f, aspect = 0.14f, angle = -45f)
        ),
        Brush(
            "broad_nib", R.string.brush_broad_nib, BrushGroup.INK,
            Dabs(Tips.square, 0.025f, scale = 1.2f, aspect = 0.14f)
        ),
        Brush(
            "quill", R.string.brush_quill, BrushGroup.INK,
            Dabs(Tips.round, 0.025f, scale = 0.9f, aspect = 0.18f, angle = -60f, fastThin = 0.4f,
                scaleChange = 0.12f, taperIn = 1f, taperOut = 2f)
        ),
        Brush(
            "dry_ink", R.string.brush_dry_ink, BrushGroup.INK,
            Strands(16, 0.9f, 0.11f, widthChange = 0.5f, gaps = 0.42f, gapLength = 2.2f,
                taperIn = 1f, taperOut = 2f)
        ),
        Brush(
            "ink_drops", R.string.brush_ink_drops, BrushGroup.INK,
            listOf(
                Dabs(Tips.round, 0.03f, scale = 0.5f, scaleChange = 0.1f, fastThin = 0.4f),
                Dabs(Tips.round, 0.35f, scale = 0.4f, scaleChange = 0.9f, scatter = 1.1f)
            ),
            reach = 1.6f
        )
    )

    private val paint = listOf(
        Brush(
            "oil", R.string.brush_oil, BrushGroup.PAINT,
            listOf(
                Dabs(Tips.rough, 0.06f, turn = 180f, tint = Tint(light = 0.03f)),
                Strands(18, 0.9f, 0.08f, widthChange = 0.5f, gaps = 0.25f, gapLength = 3f,
                    tint = Tint(light = 0.2f))
            ),
            grain = Grains.paint
        ),
        Brush(
            "acrylic", R.string.brush_acrylic, BrushGroup.PAINT,
            Strands(14, 0.92f, 0.13f, widthChange = 0.3f, gaps = 0.08f, gapLength = 4f,
                tint = Tint(light = 0.1f))
        ),
        Brush(
            "gouache", R.string.brush_gouache, BrushGroup.PAINT,
            Dabs(Tips.stick, 0.05f, scale = 1.05f, turn = 8f, follow = true, taperOut = 1f,
                tint = Tint(light = 0.025f)),
            opacity = 0.95f
        ),
        Brush(
            "wash", R.string.brush_wash, BrushGroup.PAINT,
            listOf(
                Dabs(Tips.rough, 0.08f, scale = 1.35f, turn = 180f, scaleChange = 0.2f, alpha = 0.3f),
                Dabs(Tips.cloud, 0.3f, scale = 1.7f, turn = 180f, scatter = 0.2f, alpha = 0.4f)
            ),
            opacity = 0.6f, grain = Grains.wash
        ),
        Brush(
            "dry_brush", R.string.brush_dry_brush, BrushGroup.PAINT,
            Strands(22, 1.1f, 0.05f, widthChange = 0.6f, gaps = 0.5f, gapLength = 1.6f),
            grain = Grains.rough
        ),
        Brush(
            "bristles", R.string.brush_bristles, BrushGroup.PAINT,
            Strands(12, 1f, 0.045f, widthChange = 0.5f, taperIn = 1f, taperOut = 2f,
                tint = Tint(light = 0.15f))
        ),
        Brush(
            "fan", R.string.brush_fan, BrushGroup.PAINT,
            Strands(9, 2f, 0.07f, widthChange = 0.6f, gaps = 0.18f, gapLength = 2f, taperIn = 2f,
                taperOut = 3f, tint = Tint(light = 0.1f)),
            reach = 1.4f
        ),
        Brush(
            "sponge", R.string.brush_sponge, BrushGroup.PAINT,
            Dabs(Tips.sponge, 0.45f, scale = 1.5f, turn = 180f, scaleChange = 0.2f, scatter = 0.12f,
                alpha = 0.85f)
        ),
        Brush(
            "palette_knife", R.string.brush_palette_knife, BrushGroup.PAINT,
            Dabs(Tips.stick, 0.03f, scale = 1.3f, aspect = 0.22f, follow = true, angle = 80f,
                taperIn = 0.6f, taperOut = 1.4f, tint = Tint(light = 0.09f)),
            grain = Grains.paint
        ),
        Brush(
            "roller", R.string.brush_roller, BrushGroup.PAINT,
            Dabs(Tips.pixel, 0.03f, scale = 1.6f, aspect = 0.06f, follow = true, angle = 90f),
            grain = Grains.rough, reach = 1.2f
        )
    )

    private val air = listOf(
        Brush(
            "airbrush", R.string.brush_airbrush, BrushGroup.AIR,
            Dabs(Tips.soft, 0.08f, scale = 1.8f, alpha = 0.16f), reach = 1.2f
        ),
        Brush(
            "soft_round", R.string.brush_soft_round, BrushGroup.AIR,
            Dabs(Tips.softer, 0.08f, scale = 1.6f, alpha = 0.5f), reach = 1.2f
        ),
        Brush(
            "spray_paint", R.string.brush_spray_paint, BrushGroup.AIR,
            Dabs(Tips.dust, 0.16f, scale = 2f, turn = 180f, alpha = 0.6f), reach = 1.3f
        ),
        Brush(
            "splatter", R.string.brush_splatter, BrushGroup.AIR,
            Dabs(Tips.drops, 0.6f, scale = 2.2f, turn = 180f, scaleChange = 0.4f, scatter = 0.3f),
            reach = 1.8f
        ),
        Brush(
            "smoke", R.string.brush_smoke, BrushGroup.AIR,
            Dabs(Tips.cloud, 0.18f, scale = 2.4f, turn = 180f, scaleChange = 0.5f, scatter = 0.3f,
                alpha = 0.22f),
            reach = 2f
        ),
        Brush(
            "clouds", R.string.brush_clouds, BrushGroup.AIR,
            Dabs(Tips.soft, 0.16f, scale = 1.5f, scaleChange = 0.6f, scatter = 0.55f, alpha = 0.7f,
                tint = Tint(light = 0.08f)),
            reach = 1.6f
        ),
        Brush(
            "mist", R.string.brush_mist, BrushGroup.AIR,
            Dabs(Tips.softer, 0.12f, scale = 3.4f, scatter = 0.2f, alpha = 0.07f), reach = 2.1f
        )
    )

    private val light = listOf(
        Brush(
            "neon", R.string.brush_neon, BrushGroup.LIGHT,
            listOf(
                Dabs(Tips.softer, 0.12f, scale = 2.6f, alpha = 0.22f),
                Dabs(Tips.round, 0.04f, scale = 0.5f),
                Dabs(Tips.round, 0.04f, scale = 0.24f, tint = Tint(white = 0.85f))
            ),
            reach = 1.6f
        ),
        Brush(
            "glow", R.string.brush_glow, BrushGroup.LIGHT,
            listOf(
                Dabs(Tips.softer, 0.1f, scale = 2.2f, alpha = 0.2f),
                Dabs(Tips.soft, 0.06f, scale = 0.7f, alpha = 0.5f, tint = Tint(white = 0.6f))
            ),
            reach = 1.4f
        ),
        Brush(
            "laser", R.string.brush_laser, BrushGroup.LIGHT,
            listOf(
                Dabs(Tips.softer, 0.08f, scale = 1.2f, alpha = 0.3f, taperIn = 3f, taperOut = 3f),
                Dabs(Tips.round, 0.03f, scale = 0.2f, taperIn = 3f, taperOut = 3f,
                    tint = Tint(white = 0.9f))
            )
        ),
        Brush(
            "lightning", R.string.brush_lightning, BrushGroup.LIGHT,
            listOf(
                Dabs(Tips.softer, 0.12f, scale = 2.4f, alpha = 0.14f),
                Strands(2, 0.1f, 0.1f, wave = Wave.JAGGED, waveHeight = 0.7f, waveLength = 0.7f,
                    alpha = 1f),
                Strands(1, 0f, 0.16f, wave = Wave.JAGGED, waveHeight = 0.6f, waveLength = 0.9f,
                    tint = Tint(white = 0.75f))
            ),
            reach = 1.5f
        ),
        Brush(
            "fire", R.string.brush_fire, BrushGroup.LIGHT,
            listOf(
                Dabs(Tips.soft, 0.1f, scale = 1.7f, scaleChange = 0.5f, scatter = 0.4f, alpha = 0.5f,
                    tint = Tint(palette = intArrayOf(0xFFD62A0A.toInt(), 0xFFF2540D.toInt()))),
                Dabs(Tips.drop, 0.1f, scale = 1.5f, scaleChange = 0.6f, angle = -90f, turn = 22f,
                    scatter = 0.35f, alpha = 0.8f,
                    tint = Tint(palette = intArrayOf(0xFFFF7A14.toInt(), 0xFFFFA51E.toInt()))),
                Dabs(Tips.drop, 0.14f, scale = 0.8f, scaleChange = 0.6f, angle = -90f, turn = 18f,
                    scatter = 0.2f, alpha = 0.9f,
                    tint = Tint(palette = intArrayOf(0xFFFFE04A.toInt(), 0xFFFFF3B0.toInt())))
            ),
            reach = 1.6f
        ),
        Brush(
            "sparkles", R.string.brush_sparkles, BrushGroup.LIGHT,
            Dabs(Tips.spark, 0.35f, scale = 1.2f, scaleChange = 0.8f, turn = 12f, scatter = 0.75f,
                tint = Tint(light = 0.2f)),
            reach = 1.6f
        ),
        Brush(
            "stardust", R.string.brush_stardust, BrushGroup.LIGHT,
            listOf(
                Dabs(Tips.dust, 0.3f, scale = 2.4f, turn = 180f, alpha = 0.55f,
                    tint = Tint(hue = 0.12f, light = 0.25f)),
                Dabs(Tips.spark, 0.8f, scale = 0.9f, scaleChange = 0.7f, scatter = 0.9f,
                    tint = Tint(white = 0.5f))
            ),
            reach = 1.7f
        ),
        Brush(
            "rainbow", R.string.brush_rainbow, BrushGroup.LIGHT,
            Dabs(Tips.round, 0.05f, tint = Tint(rainbow = 14f))
        ),
        Brush(
            "galaxy", R.string.brush_galaxy, BrushGroup.LIGHT,
            listOf(
                Dabs(Tips.cloud, 0.14f, scale = 2.2f, turn = 180f, scatter = 0.25f, alpha = 0.55f,
                    tint = Tint(hue = 0.3f)),
                Dabs(Tips.round, 0.12f, scale = 0.12f, scaleChange = 0.7f, scatter = 0.95f,
                    tint = Tint(white = 0.9f))
            ),
            reach = 1.7f
        )
    )

    private val nature = listOf(
        Brush(
            "grass", R.string.brush_grass, BrushGroup.NATURE,
            Dabs(Tips.blade, 0.09f, scale = 1.9f, scaleChange = 0.5f, angle = -90f, turn = 28f,
                scatter = 0.12f, tint = Tint(light = 0.22f)),
            reach = 2.2f
        ),
        Brush(
            "leaves", R.string.brush_leaves, BrushGroup.NATURE,
            Dabs(Tips.leaf, 0.42f, scale = 1.2f, scaleChange = 0.4f, turn = 180f, scatter = 0.55f,
                tint = Tint(hue = 0.1f, light = 0.15f)),
            reach = 1.5f
        ),
        Brush(
            "vine", R.string.brush_vine, BrushGroup.NATURE,
            listOf(
                Strands(1, 0f, 0.12f, wave = Wave.SINE, waveHeight = 0.12f, waveLength = 2.4f),
                Dabs(Tips.leaf, 0.6f, scale = 0.8f, scaleChange = 0.25f, follow = true,
                    alternate = 0.36f, turn = 35f, tint = Tint(light = 0.12f))
            )
        ),
        Brush(
            "flowers", R.string.brush_flowers, BrushGroup.NATURE,
            Dabs(Tips.flower, 0.9f, scale = 1.3f, scaleChange = 0.45f, turn = 180f, scatter = 0.4f,
                tint = Tint(hue = 0.12f, light = 0.12f)),
            reach = 1.4f
        ),
        Brush(
            "petals", R.string.brush_petals, BrushGroup.NATURE,
            Dabs(Tips.petal, 0.5f, scale = 0.75f, scaleChange = 0.4f, turn = 180f, scatter = 0.8f,
                alpha = 0.85f, tint = Tint(light = 0.18f)),
            reach = 1.4f
        ),
        Brush(
            "butterflies", R.string.brush_butterflies, BrushGroup.NATURE,
            Dabs(Tips.butterfly, 1.5f, scale = 1.4f, scaleChange = 0.4f, turn = 40f, scatter = 0.5f,
                tint = Tint(hue = 0.2f)),
            reach = 1.5f
        ),
        Brush(
            "snow", R.string.brush_snow, BrushGroup.NATURE,
            Dabs(Tips.snowflake, 0.65f, scale = 1f, scaleChange = 0.6f, turn = 180f, scatter = 0.8f),
            reach = 1.5f
        ),
        Brush(
            "rain", R.string.brush_rain, BrushGroup.NATURE,
            Dabs(Tips.drop, 0.18f, scale = 0.9f, scaleChange = 0.5f, aspect = 0.6f, angle = -75f,
                scatter = 0.95f, alpha = 0.75f, alphaChange = 0.4f),
            reach = 1.6f
        ),
        Brush(
            "bubbles", R.string.brush_bubbles, BrushGroup.NATURE,
            Dabs(Tips.bubble, 0.4f, scale = 1.1f, scaleChange = 0.8f, scatter = 0.7f, alpha = 0.9f),
            reach = 1.4f
        ),
        Brush(
            "fur", R.string.brush_fur, BrushGroup.NATURE,
            Dabs(Tips.hair, 0.05f, scale = 1.4f, scaleChange = 0.5f, follow = true, turn = 38f,
                scatter = 0.42f, amount = 3, tint = Tint(light = 0.25f)),
            reach = 2f
        )
    )

    private val pattern = listOf(
        Brush(
            "dashes", R.string.brush_dashes, BrushGroup.PATTERN,
            Strands(1, 0f, 0.5f, gaps = 0.5f, gapLength = 2f, even = true, cap = Paint.Cap.BUTT)
        ),
        Brush(
            "dots", R.string.brush_dots, BrushGroup.PATTERN, Dabs(Tips.round, 1.1f, scale = 0.7f)
        ),
        Brush(
            "double_line", R.string.brush_double_line, BrushGroup.PATTERN, Strands(2, 0.8f, 0.2f)
        ),
        Brush(
            "wave", R.string.brush_wave, BrushGroup.PATTERN,
            Strands(1, 0f, 0.22f, wave = Wave.SINE, waveHeight = 0.42f, waveLength = 1.6f)
        ),
        Brush(
            "zigzag", R.string.brush_zigzag, BrushGroup.PATTERN,
            Strands(1, 0f, 0.2f, wave = Wave.ZIGZAG, waveHeight = 0.45f, waveLength = 1.1f)
        ),
        Brush(
            "braid", R.string.brush_braid, BrushGroup.PATTERN,
            Strands(3, 0f, 0.18f, wave = Wave.SINE, waveHeight = 0.4f, waveLength = 2.4f,
                tint = Tint(light = 0.18f))
        ),
        Brush(
            "spring", R.string.brush_spring, BrushGroup.PATTERN,
            Strands(1, 0f, 0.13f, wave = Wave.LOOP, waveHeight = 0.42f, waveLength = 0.75f)
        ),
        Brush(
            "chain", R.string.brush_chain, BrushGroup.PATTERN,
            listOf(
                Dabs(Tips.link, 1.4f, follow = true),
                Dabs(Tips.square, 0.7f, scale = 0.6f, aspect = 0.26f, follow = true)
            )
        ),
        Brush(
            "stitches", R.string.brush_stitches, BrushGroup.PATTERN,
            Dabs(Tips.square, 0.55f, scale = 0.9f, aspect = 0.16f, follow = true, angle = 55f)
        ),
        Brush(
            "rails", R.string.brush_rails, BrushGroup.PATTERN,
            listOf(
                Dabs(Tips.square, 0.5f, scale = 1.4f, aspect = 0.13f, follow = true, angle = 90f),
                Strands(2, 0.8f, 0.12f)
            )
        ),
        Brush(
            "arrows", R.string.brush_arrows, BrushGroup.PATTERN,
            Dabs(Tips.arrow, 0.95f, scale = 0.95f, follow = true)
        ),
        Brush(
            "rings", R.string.brush_rings, BrushGroup.PATTERN, Dabs(Tips.ring, 0.55f)
        )
    )

    private val stamp = listOf(
        Brush(
            "hearts", R.string.brush_hearts, BrushGroup.STAMP,
            Dabs(Tips.heart, 1.2f, scale = 1.2f, scaleChange = 0.4f, turn = 20f, scatter = 0.25f,
                tint = Tint(light = 0.12f)),
            reach = 1.3f
        ),
        Brush(
            "stars", R.string.brush_stars, BrushGroup.STAMP,
            Dabs(Tips.star, 1.1f, scale = 1.3f, scaleChange = 0.5f, turn = 36f, scatter = 0.3f,
                tint = Tint(light = 0.12f)),
            reach = 1.3f
        ),
        Brush(
            "confetti", R.string.brush_confetti, BrushGroup.STAMP,
            Dabs(Tips.pixel, 0.22f, scale = 0.42f, aspect = 0.55f, scaleChange = 0.4f, turn = 180f,
                scatter = 1f, tint = Tint(hue = 1f)),
            reach = 1.5f
        ),
        Brush(
            "paws", R.string.brush_paws, BrushGroup.STAMP,
            Dabs(Tips.paw, 1f, scale = 0.95f, follow = true, alternate = 0.42f), reach = 1.2f
        ),
        Brush(
            "notes", R.string.brush_notes, BrushGroup.STAMP,
            Dabs(Tips.note, 1.3f, scale = 1.2f, scaleChange = 0.35f, turn = 16f, scatter = 0.35f),
            reach = 1.3f
        ),
        Brush(
            "pixels", R.string.brush_pixels, BrushGroup.STAMP,
            Dabs(Tips.pixel, 0.25f, scale = 0.24f, scatter = 0.7f, scaleChange = 0.5f, amount = 2,
                tint = Tint(light = 0.2f)),
            reach = 1.2f
        ),
        Brush(
            "triangles", R.string.brush_triangles, BrushGroup.STAMP,
            Dabs(Tips.triangle, 0.6f, scaleChange = 0.5f, turn = 180f, scatter = 0.45f,
                alpha = 0.85f, tint = Tint(hue = 0.15f, light = 0.15f)),
            reach = 1.3f
        )
    )

    val all: List<Brush> = basic + sketch + ink + paint + air + light + nature + pattern + stamp

    private val byId = all.associateBy { it.id }

    /** Images of newer versions can have unknown brushes. */
    fun find(id: String?): Brush = byId[id] ?: pen
}
