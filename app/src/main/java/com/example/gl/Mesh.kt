package com.example.gl

import android.opengl.GLES20
import androidx.compose.ui.graphics.Color
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Interleaved triangle mesh: (px, py, pz, nx, ny, nz, r, g, b, a) = 10 floats per vertex.
 */
class ColorMesh(data: FloatArray, val vertexCount: Int) {
    val buffer: FloatBuffer = ByteBuffer.allocateDirect(data.size * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
        .apply {
            put(data)
            position(0)
        }

    fun draw(posLoc: Int, normLoc: Int, colLoc: Int) {
        val stride = 10 * 4
        buffer.position(0)
        GLES20.glVertexAttribPointer(posLoc, 3, GLES20.GL_FLOAT, false, stride, buffer)
        GLES20.glEnableVertexAttribArray(posLoc)

        buffer.position(3)
        GLES20.glVertexAttribPointer(normLoc, 3, GLES20.GL_FLOAT, false, stride, buffer)
        GLES20.glEnableVertexAttribArray(normLoc)

        buffer.position(6)
        GLES20.glVertexAttribPointer(colLoc, 4, GLES20.GL_FLOAT, false, stride, buffer)
        GLES20.glEnableVertexAttribArray(colLoc)

        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, vertexCount)
    }
}

/**
 * Simple textured quad mesh for crisp expressive 3D face decals and contact shadows.
 * Interleaved: (px, py, pz, u, v) = 5 floats per vertex.
 */
class TexturedQuad(halfW: Float, halfH: Float, zOffset: Float = 0f, horizontal: Boolean = false) {
    val buffer: FloatBuffer
    val vertexCount = 6

    init {
        val data = if (horizontal) {
            floatArrayOf(
                -halfW, zOffset, -halfH, 0f, 0f,
                -halfW, zOffset, halfH, 0f, 1f,
                halfW, zOffset, halfH, 1f, 1f,
                -halfW, zOffset, -halfH, 0f, 0f,
                halfW, zOffset, halfH, 1f, 1f,
                halfW, zOffset, -halfH, 1f, 0f,
            )
        } else {
            floatArrayOf(
                -halfW, halfH, zOffset, 0f, 0f,
                -halfW, -halfH, zOffset, 0f, 1f,
                halfW, -halfH, zOffset, 1f, 1f,
                -halfW, halfH, zOffset, 0f, 0f,
                halfW, -halfH, zOffset, 1f, 1f,
                halfW, halfH, zOffset, 1f, 0f,
            )
        }
        buffer = ByteBuffer.allocateDirect(data.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .apply {
                put(data)
                position(0)
            }
    }

    fun draw(posLoc: Int, uvLoc: Int) {
        val stride = 5 * 4
        buffer.position(0)
        GLES20.glVertexAttribPointer(posLoc, 3, GLES20.GL_FLOAT, false, stride, buffer)
        GLES20.glEnableVertexAttribArray(posLoc)

        buffer.position(3)
        GLES20.glVertexAttribPointer(uvLoc, 2, GLES20.GL_FLOAT, false, stride, buffer)
        GLES20.glEnableVertexAttribArray(uvLoc)

        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, vertexCount)
    }
}

/**
 * Procedural low-poly toy-clay mesh builder with flat facet normals for Nintendo miniature crispness.
 */
class MeshBuilder(initialCap: Int = 2048) {
    private var data = FloatArray(initialCap)
    private var size = 0

    private fun ensure(extra: Int) {
        if (size + extra > data.size) {
            val newCap = maxOf(data.size * 2, size + extra + 1024)
            data = data.copyOf(newCap)
        }
    }

    fun vertex(p: Vec3, n: Vec3, c: Color) {
        ensure(10)
        data[size++] = p.x
        data[size++] = p.y
        data[size++] = p.z
        data[size++] = n.x
        data[size++] = n.y
        data[size++] = n.z
        data[size++] = c.red
        data[size++] = c.green
        data[size++] = c.blue
        data[size++] = c.alpha
    }

    fun tri(a: Vec3, b: Vec3, c: Vec3, color: Color, smoothNormals: Boolean = false, center: Vec3 = Vec3(0f, 0f, 0f)) {
        if (smoothNormals) {
            vertex(a, (a - center).normalized(), color)
            vertex(b, (b - center).normalized(), color)
            vertex(c, (c - center).normalized(), color)
        } else {
            val n = (b - a).cross(c - a).normalized()
            vertex(a, n, color)
            vertex(b, n, color)
            vertex(c, n, color)
        }
    }

    fun quad(a: Vec3, b: Vec3, c: Vec3, d: Vec3, color: Color) {
        tri(a, b, c, color)
        tri(a, c, d, color)
    }

    fun addBox(cx: Float, cy: Float, cz: Float, sx: Float, sy: Float, sz: Float, color: Color) {
        val hx = sx * 0.5f
        val hy = sy * 0.5f
        val hz = sz * 0.5f
        val p000 = Vec3(cx - hx, cy - hy, cz - hz)
        val p100 = Vec3(cx + hx, cy - hy, cz - hz)
        val p110 = Vec3(cx + hx, cy + hy, cz - hz)
        val p010 = Vec3(cx - hx, cy + hy, cz - hz)
        val p001 = Vec3(cx - hx, cy - hy, cz + hz)
        val p101 = Vec3(cx + hx, cy - hy, cz + hz)
        val p111 = Vec3(cx + hx, cy + hy, cz + hz)
        val p011 = Vec3(cx - hx, cy + hy, cz + hz)

        // Front (+Z)
        quad(p001, p101, p111, p011, color)
        // Back (-Z)
        quad(p100, p000, p010, p110, color)
        // Left (-X)
        quad(p000, p001, p011, p010, color)
        // Right (+X)
        quad(p101, p100, p110, p111, color)
        // Top (+Y)
        quad(p011, p111, p110, p010, color)
        // Bottom (-Y)
        quad(p000, p100, p101, p001, color)
    }

    fun addCylinder(
        cx: Float,
        yBottom: Float,
        cz: Float,
        rBottom: Float,
        rTop: Float,
        height: Float,
        segments: Int,
        color: Color,
        capTop: Boolean = true,
        capBottom: Boolean = false,
        leanX: Float = 0f,
        leanZ: Float = 0f,
    ) {
        val topCenter = Vec3(cx + leanX, yBottom + height, cz + leanZ)
        val botCenter = Vec3(cx, yBottom, cz)
        for (i in 0 until segments) {
            val a0 = (i.toFloat() / segments) * (2f * PI.toFloat())
            val a1 = ((i + 1).toFloat() / segments) * (2f * PI.toFloat())
            val c0 = cos(a0)
            val s0 = sin(a0)
            val c1 = cos(a1)
            val s1 = sin(a1)

            val b0 = Vec3(cx + c0 * rBottom, yBottom, cz + s0 * rBottom)
            val b1 = Vec3(cx + c1 * rBottom, yBottom, cz + s1 * rBottom)
            val t0 = Vec3(cx + leanX + c0 * rTop, yBottom + height, cz + leanZ + s0 * rTop)
            val t1 = Vec3(cx + leanX + c1 * rTop, yBottom + height, cz + leanZ + s1 * rTop)

            if (rTop > 0.001f) {
                quad(b1, b0, t0, t1, color)
            } else {
                tri(b1, b0, topCenter, color)
            }
            if (capTop && rTop > 0.001f) {
                tri(topCenter, t1, t0, color)
            }
            if (capBottom && rBottom > 0.001f) {
                tri(botCenter, b0, b1, color)
            }
        }
    }

    fun addSphere(
        cx: Float,
        cy: Float,
        cz: Float,
        rx: Float,
        ry: Float = rx,
        rz: Float = rx,
        latBands: Int = 8,
        lonBands: Int = 12,
        color: Color,
        smooth: Boolean = true,
    ) {
        val center = Vec3(cx, cy, cz)
        for (lat in 0 until latBands) {
            val t0 = (lat.toFloat() / latBands) * PI.toFloat()
            val t1 = ((lat + 1).toFloat() / latBands) * PI.toFloat()
            val sin0 = sin(t0)
            val cos0 = cos(t0)
            val sin1 = sin(t1)
            val cos1 = cos(t1)

            for (lon in 0 until lonBands) {
                val p0 = (lon.toFloat() / lonBands) * 2f * PI.toFloat()
                val p1 = ((lon + 1).toFloat() / lonBands) * 2f * PI.toFloat()

                val v00 = Vec3(cx + rx * sin0 * cos(p0), cy + ry * cos0, cz + rz * sin0 * sin(p0))
                val v01 = Vec3(cx + rx * sin0 * cos(p1), cy + ry * cos0, cz + rz * sin0 * sin(p1))
                val v10 = Vec3(cx + rx * sin1 * cos(p0), cy + ry * cos1, cz + rz * sin1 * sin(p0))
                val v11 = Vec3(cx + rx * sin1 * cos(p1), cy + ry * cos1, cz + rz * sin1 * sin(p1))

                if (lat != 0) tri(v00, v01, v11, color, smooth, center)
                if (lat != latBands - 1) tri(v00, v11, v10, color, smooth, center)
            }
        }
    }

    fun addPyramidRoof(cx: Float, yBase: Float, cz: Float, sx: Float, sz: Float, height: Float, color: Color) {
        val hx = sx * 0.5f
        val hz = sz * 0.5f
        val apex = Vec3(cx, yBase + height, cz)
        val p00 = Vec3(cx - hx, yBase, cz - hz)
        val p10 = Vec3(cx + hx, yBase, cz - hz)
        val p11 = Vec3(cx + hx, yBase, cz + hz)
        val p01 = Vec3(cx - hx, yBase, cz + hz)
        tri(p01, p11, apex, color)
        tri(p11, p10, apex, color)
        tri(p10, p00, apex, color)
        tri(p00, p01, apex, color)
    }

    fun addGableRoof(cx: Float, yBase: Float, cz: Float, sx: Float, sz: Float, height: Float, color: Color) {
        val hx = sx * 0.5f
        val hz = sz * 0.5f
        val rL = Vec3(cx - hx, yBase + height, cz)
        val rR = Vec3(cx + hx, yBase + height, cz)
        val p00 = Vec3(cx - hx, yBase, cz - hz)
        val p10 = Vec3(cx + hx, yBase, cz - hz)
        val p11 = Vec3(cx + hx, yBase, cz + hz)
        val p01 = Vec3(cx - hx, yBase, cz + hz)
        quad(p01, p11, rR, rL, color)
        quad(p10, p00, rL, rR, color)
        tri(p00, p01, rL, color)
        tri(p11, p10, rR, color)
    }

    /**
     * Adds an oriented box (useful for leaning palm fronds, diagonal straps, horns, boat outriggers).
     */
    fun addBeam(a: Vec3, b: Vec3, thickness: Float, color: Color) {
        val dir = (b - a).normalized()
        val ref = if (kotlin.math.abs(dir.y) > 0.9f) Vec3(1f, 0f, 0f) else Vec3(0f, 1f, 0f)
        val side = dir.cross(ref).normalized() * (thickness * 0.5f)
        val up = side.cross(dir).normalized() * (thickness * 0.5f)
        val a0 = a - side - up
        val a1 = a + side - up
        val a2 = a + side + up
        val a3 = a - side + up
        val b0 = b - side - up
        val b1 = b + side - up
        val b2 = b + side + up
        val b3 = b - side + up
        quad(a0, a1, b1, b0, color)
        quad(a1, a2, b2, b1, color)
        quad(a2, a3, b3, b2, color)
        quad(a3, a0, b0, b3, color)
        quad(b0, b1, b2, b3, color)
        quad(a3, a2, a1, a0, color)
    }

    fun build(): ColorMesh = ColorMesh(data.copyOf(size), size / 10)
}
