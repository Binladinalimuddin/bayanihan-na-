package com.example.gl

import android.opengl.GLES20

/**
 * Custom GLSL shaders tuned for Nintendo miniature diorama lighting:
 * Half-Lambert soft wrap sunlight + cool sky / warm sand hemisphere bounce + subtle clay rim glow + pastel fog.
 */
class LitShaderProgram {
    val programId: Int
    val uMvpLoc: Int
    val uModelLoc: Int
    val uSunDirLoc: Int
    val uFogColorLoc: Int
    val uSkyHemiLoc: Int
    val uGroundHemiLoc: Int
    val uSunColorLoc: Int
    val uFogDensityLoc: Int
    val uTintLoc: Int
    val aPosLoc: Int
    val aNormLoc: Int
    val aColorLoc: Int

    init {
        val vs = """
            uniform mat4 uMVP;
            uniform mat4 uModel;
            uniform vec4 uTint;
            attribute vec3 aPos;
            attribute vec3 aNormal;
            attribute vec4 aColor;
            varying vec3 vNormal;
            varying vec4 vColor;
            varying float vDist;
            void main() {
                gl_Position = uMVP * vec4(aPos, 1.0);
                vNormal = normalize((uModel * vec4(aNormal, 0.0)).xyz);
                vColor = aColor * uTint;
                vDist = gl_Position.w;
            }
        """.trimIndent()

        val fs = """
            precision mediump float;
            uniform vec3 uSunDir;
            uniform vec3 uFogColor;
            uniform vec3 uSkyHemi;
            uniform vec3 uGroundHemi;
            uniform vec3 uSunColor;
            uniform float uFogDensity;
            varying vec3 vNormal;
            varying vec4 vColor;
            varying float vDist;
            void main() {
                vec3 n = normalize(vNormal);
                vec3 l = normalize(uSunDir);
                // Soft creamy Half-Lambert wrap diffuse for miniature clay charm
                float diff = clamp(dot(n, l) * 0.45 + 0.55, 0.0, 1.0);
                // Hemisphere warm/cool fill
                float hemiFactor = n.y * 0.5 + 0.5;
                vec3 hemi = mix(uGroundHemi, uSkyHemi, hemiFactor);
                // Subtle warm silhouette rim boost (avoid pow(0.0, 2.0) undefined behavior in GLSL ES 1.00)
                float rimT = clamp(1.0 - max(n.y, 0.0), 0.0, 1.0);
                float rim = rimT * rimT * 0.08;
                vec3 lit = vColor.rgb * (hemi * 0.58 + uSunColor * diff * 0.62) + vec3(rim);
                // Soft pastel aerial fog
                float fog = clamp(1.0 - exp(-uFogDensity * vDist * vDist * 0.00045), 0.0, 0.68);
                vec3 finalCol = mix(lit, uFogColor, fog);
                gl_FragColor = vec4(finalCol, vColor.a);
            }
        """.trimIndent()

        programId = compileProgram(vs, fs)
        uMvpLoc = GLES20.glGetUniformLocation(programId, "uMVP")
        uModelLoc = GLES20.glGetUniformLocation(programId, "uModel")
        uSunDirLoc = GLES20.glGetUniformLocation(programId, "uSunDir")
        uFogColorLoc = GLES20.glGetUniformLocation(programId, "uFogColor")
        uSkyHemiLoc = GLES20.glGetUniformLocation(programId, "uSkyHemi")
        uGroundHemiLoc = GLES20.glGetUniformLocation(programId, "uGroundHemi")
        uSunColorLoc = GLES20.glGetUniformLocation(programId, "uSunColor")
        uFogDensityLoc = GLES20.glGetUniformLocation(programId, "uFogDensity")
        uTintLoc = GLES20.glGetUniformLocation(programId, "uTint")
        aPosLoc = GLES20.glGetAttribLocation(programId, "aPos")
        aNormLoc = GLES20.glGetAttribLocation(programId, "aNormal")
        aColorLoc = GLES20.glGetAttribLocation(programId, "aColor")
    }
}

class TexturedShaderProgram {
    val programId: Int
    val uMvpLoc: Int
    val uTexLoc: Int
    val uAlphaLoc: Int
    val aPosLoc: Int
    val aUvLoc: Int

    init {
        val vs = """
            uniform mat4 uMVP;
            attribute vec3 aPos;
            attribute vec2 aUV;
            varying vec2 vUV;
            void main() {
                gl_Position = uMVP * vec4(aPos, 1.0);
                vUV = aUV;
            }
        """.trimIndent()

        val fs = """
            precision mediump float;
            uniform sampler2D uTex;
            uniform float uAlpha;
            varying vec2 vUV;
            void main() {
                vec4 c = texture2D(uTex, vUV);
                if (c.a < 0.06) discard;
                gl_FragColor = vec4(c.rgb, c.a * uAlpha);
            }
        """.trimIndent()

        programId = compileProgram(vs, fs)
        uMvpLoc = GLES20.glGetUniformLocation(programId, "uMVP")
        uTexLoc = GLES20.glGetUniformLocation(programId, "uTex")
        uAlphaLoc = GLES20.glGetUniformLocation(programId, "uAlpha")
        aPosLoc = GLES20.glGetAttribLocation(programId, "aPos")
        aUvLoc = GLES20.glGetAttribLocation(programId, "aUV")
    }
}

private fun compileShader(type: Int, src: String): Int {
    val id = GLES20.glCreateShader(type)
    GLES20.glShaderSource(id, src)
    GLES20.glCompileShader(id)
    val status = IntArray(1)
    GLES20.glGetShaderiv(id, GLES20.GL_COMPILE_STATUS, status, 0)
    if (status[0] == 0) {
        val log = GLES20.glGetShaderInfoLog(id)
        GLES20.glDeleteShader(id)
        error("Shader compile error: $log")
    }
    return id
}

private fun compileProgram(vsSrc: String, fsSrc: String): Int {
    val vs = compileShader(GLES20.GL_VERTEX_SHADER, vsSrc)
    val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, fsSrc)
    val prog = GLES20.glCreateProgram()
    GLES20.glAttachShader(prog, vs)
    GLES20.glAttachShader(prog, fs)
    GLES20.glLinkProgram(prog)
    val status = IntArray(1)
    GLES20.glGetProgramiv(prog, GLES20.GL_LINK_STATUS, status, 0)
    if (status[0] == 0) {
        val log = GLES20.glGetProgramInfoLog(prog)
        GLES20.glDeleteProgram(prog)
        error("Program link error: $log")
    }
    GLES20.glDeleteShader(vs)
    GLES20.glDeleteShader(fs)
    return prog
}
