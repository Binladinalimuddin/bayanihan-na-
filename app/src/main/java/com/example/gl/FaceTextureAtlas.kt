package com.example.gl

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.opengl.GLES20
import android.opengl.GLUtils
import com.example.game.Expression

enum class FaceSpecies {
    CHIBI_BABAE,
    CHIBI_LALAKI,
    TAMARAW,
    CHICKEN,
    ASKAL,
    MIGUEL,
}

enum class FaceFrame {
    NEUTRAL,
    HAPPY,
    JOY,
    SKEPTICAL,
    SURPRISED,
    BLINK,
    TALK,
}

/**
 * Generates crisp, expressive Nintendo/Animal-Crossing-style face decal textures
 * and soft radial contact shadow textures uploaded directly to OpenGL ES.
 */
class FaceTextureAtlas {
    private val cache = mutableMapOf<Pair<FaceSpecies, FaceFrame>, Int>()
    var shadowTexId: Int = 0
        private set

    fun initialize() {
        cache.clear()
        shadowTexId = uploadBitmap(createContactShadowBitmap())
    }

    fun getFaceTexture(species: FaceSpecies, expression: Expression, blinking: Boolean, talking: Boolean): Int {
        val frame = when {
            blinking -> FaceFrame.BLINK
            talking -> FaceFrame.TALK
            expression == Expression.JOY -> FaceFrame.JOY
            expression == Expression.SKEPTICAL -> FaceFrame.SKEPTICAL
            expression == Expression.SURPRISED -> FaceFrame.SURPRISED
            expression == Expression.HAPPY -> FaceFrame.HAPPY
            else -> FaceFrame.NEUTRAL
        }
        val key = species to frame
        return cache.getOrPut(key) { uploadBitmap(createFaceBitmap(species, frame)) }
    }

    private fun uploadBitmap(bmp: Bitmap): Int {
        val tex = IntArray(1)
        GLES20.glGenTextures(1, tex, 0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, tex[0])
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bmp, 0)
        bmp.recycle()
        return tex[0]
    }

    private fun createContactShadowBitmap(): Bitmap {
        val size = 128
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        for (i in 0 until 20) {
            val f = i / 20f
            val r = (size * 0.48f) * (1f - f * 0.85f)
            p.color = Color.argb(((f * f) * 14).toInt().coerceIn(0, 28), 30, 41, 59)
            c.drawCircle(size / 2f, size / 2f, r, p)
        }
        return bmp
    }

    private fun createFaceBitmap(species: FaceSpecies, frame: FaceFrame): Bitmap {
        val s = 256
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        val eyeY = if (species == FaceSpecies.CHICKEN) 108f else 118f
        val eyeSep = if (species == FaceSpecies.TAMARAW) 60f else 54f
        val leftX = 128f - eyeSep
        val rightX = 128f + eyeSep

        // Rosy Nintendo blush cheeks
        val blushColor = when (species) {
            FaceSpecies.CHIBI_BABAE, FaceSpecies.CHICKEN -> Color.argb(145, 255, 118, 138)
            FaceSpecies.TAMARAW -> Color.argb(115, 238, 132, 120)
            else -> Color.argb(120, 248, 122, 130)
        }
        paint.style = Paint.Style.FILL
        paint.color = blushColor
        c.drawOval(RectF(leftX - 30f, eyeY + 28f, leftX + 22f, eyeY + 56f), paint)
        c.drawOval(RectF(rightX - 22f, eyeY + 28f, rightX + 30f, eyeY + 56f), paint)

        // Animal muzzle / nose patch accents
        if (species == FaceSpecies.TAMARAW) {
            paint.color = Color.rgb(184, 152, 128)
            c.drawOval(RectF(66f, 138f, 190f, 214f), paint)
            paint.color = Color.rgb(52, 38, 34)
            c.drawOval(RectF(96f, 162f, 112f, 178f), paint)
            c.drawOval(RectF(144f, 162f, 160f, 178f), paint)
        } else if (species == FaceSpecies.ASKAL) {
            paint.color = Color.rgb(248, 229, 204)
            c.drawOval(RectF(72f, 136f, 184f, 214f), paint)
            paint.color = Color.rgb(34, 30, 30)
            c.drawOval(RectF(108f, 146f, 148f, 174f), paint)
            paint.color = Color.argb(160, 255, 255, 255)
            c.drawOval(RectF(114f, 150f, 128f, 158f), paint)
        }

        // Expressive Eyebrows
        paint.style = Paint.Style.STROKE
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeWidth = 9f
        paint.color = when (species) {
            FaceSpecies.TAMARAW -> Color.rgb(48, 35, 30)
            FaceSpecies.ASKAL -> Color.rgb(108, 70, 38)
            FaceSpecies.CHICKEN -> Color.rgb(180, 62, 54)
            else -> Color.rgb(56, 38, 32)
        }
        when (frame) {
            FaceFrame.SKEPTICAL -> {
                c.drawLine(leftX - 18f, eyeY - 36f, leftX + 18f, eyeY - 26f, paint)
                c.drawLine(rightX - 18f, eyeY - 28f, rightX + 18f, eyeY - 40f, paint)
            }
            FaceFrame.SURPRISED -> {
                c.drawArc(RectF(leftX - 18f, eyeY - 56f, leftX + 18f, eyeY - 30f), 195f, 150f, false, paint)
                c.drawArc(RectF(rightX - 18f, eyeY - 56f, rightX + 18f, eyeY - 30f), 195f, 150f, false, paint)
            }
            FaceFrame.JOY -> {
                c.drawArc(RectF(leftX - 18f, eyeY - 48f, leftX + 18f, eyeY - 24f), 195f, 150f, false, paint)
                c.drawArc(RectF(rightX - 18f, eyeY - 48f, rightX + 18f, eyeY - 24f), 195f, 150f, false, paint)
            }
            else -> {
                c.drawArc(RectF(leftX - 16f, eyeY - 42f, leftX + 16f, eyeY - 22f), 200f, 140f, false, paint)
                c.drawArc(RectF(rightX - 16f, eyeY - 42f, rightX + 16f, eyeY - 22f), 200f, 140f, false, paint)
            }
        }

        // Eyes
        val ink = Color.rgb(30, 26, 28)
        when (frame) {
            FaceFrame.BLINK -> {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 11f
                paint.color = ink
                c.drawLine(leftX - 20f, eyeY + 6f, leftX + 20f, eyeY + 6f, paint)
                c.drawLine(rightX - 20f, eyeY + 6f, rightX + 20f, eyeY + 6f, paint)
            }
            FaceFrame.JOY -> {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 12f
                paint.color = ink
                c.drawArc(RectF(leftX - 22f, eyeY - 12f, leftX + 22f, eyeY + 26f), 195f, 150f, false, paint)
                c.drawArc(RectF(rightX - 22f, eyeY - 12f, rightX + 22f, eyeY + 26f), 195f, 150f, false, paint)
            }
            FaceFrame.SKEPTICAL -> {
                paint.style = Paint.Style.FILL
                paint.color = ink
                c.drawOval(RectF(leftX - 18f, eyeY - 6f, leftX + 18f, eyeY + 22f), paint)
                c.drawOval(RectF(rightX - 18f, eyeY - 6f, rightX + 18f, eyeY + 22f), paint)
                paint.color = Color.WHITE
                c.drawCircle(leftX - 5f, eyeY + 2f, 6f, paint)
                c.drawCircle(rightX - 5f, eyeY + 2f, 6f, paint)
                // Half-closed eyelid line
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 10f
                paint.color = ink
                c.drawLine(leftX - 22f, eyeY - 8f, leftX + 22f, eyeY - 4f, paint)
                c.drawLine(rightX - 22f, eyeY - 4f, rightX + 22f, eyeY - 8f, paint)
            }
            else -> {
                // Big glossy Animal Crossing / Nintendo eyes with double sparkle catchlights!
                val r = if (frame == FaceFrame.SURPRISED) 24f else 22f
                paint.style = Paint.Style.FILL
                paint.color = ink
                c.drawOval(RectF(leftX - r * 0.9f, eyeY - r, leftX + r * 0.9f, eyeY + r), paint)
                c.drawOval(RectF(rightX - r * 0.9f, eyeY - r, rightX + r * 0.9f, eyeY + r), paint)
                // Big upper sparkle
                paint.color = Color.WHITE
                c.drawCircle(leftX - 6f, eyeY - 8f, 8.5f, paint)
                c.drawCircle(rightX - 6f, eyeY - 8f, 8.5f, paint)
                // Tiny lower sparkle
                c.drawCircle(leftX + 7f, eyeY + 9f, 4.2f, paint)
                c.drawCircle(rightX + 7f, eyeY + 9f, 4.2f, paint)
                // Eyelashes for Babae & Aling Bebang
                if (species == FaceSpecies.CHIBI_BABAE || species == FaceSpecies.CHICKEN) {
                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = 7f
                    paint.color = ink
                    c.drawLine(leftX - 17f, eyeY - 14f, leftX - 28f, eyeY - 22f, paint)
                    c.drawLine(rightX + 17f, eyeY - 14f, rightX + 28f, eyeY - 22f, paint)
                }
            }
        }

        // Cute Expressive Mouth (skip for chicken since she has a 3D beak!)
        if (species != FaceSpecies.CHICKEN) {
            val my = if (species == FaceSpecies.TAMARAW || species == FaceSpecies.ASKAL) 184f else 172f
            when (frame) {
                FaceFrame.JOY, FaceFrame.TALK -> {
                    val mPath = Path().apply {
                        moveTo(104f, my - 6f)
                        lineTo(152f, my - 6f)
                        quadTo(152f, my + 26f, 128f, my + 26f)
                        quadTo(104f, my + 26f, 104f, my - 6f)
                        close()
                    }
                    paint.style = Paint.Style.FILL
                    paint.color = Color.rgb(186, 54, 68)
                    c.drawPath(mPath, paint)
                    // Little pink tongue
                    paint.color = Color.rgb(255, 134, 148)
                    c.drawOval(RectF(114f, my + 8f, 142f, my + 25f), paint)
                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = 7f
                    paint.color = Color.rgb(74, 42, 42)
                    c.drawPath(mPath, paint)
                }
                FaceFrame.SURPRISED -> {
                    paint.style = Paint.Style.FILL
                    paint.color = Color.rgb(168, 56, 68)
                    c.drawOval(RectF(116f, my - 10f, 140f, my + 18f), paint)
                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = 6f
                    paint.color = Color.rgb(74, 42, 42)
                    c.drawOval(RectF(116f, my - 10f, 140f, my + 18f), paint)
                }
                FaceFrame.SKEPTICAL -> {
                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = 8.5f
                    paint.color = Color.rgb(74, 42, 42)
                    c.drawLine(112f, my + 4f, 144f, my - 2f, paint)
                }
                else -> {
                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = 8.5f
                    paint.color = Color.rgb(74, 42, 42)
                    c.drawArc(RectF(108f, my - 18f, 148f, my + 12f), 18f, 144f, false, paint)
                }
            }
        }
        return bmp
    }
}
