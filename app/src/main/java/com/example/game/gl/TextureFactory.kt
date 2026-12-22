package com.example.game.gl

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.opengl.GLES30
import android.opengl.GLUtils
import kotlin.random.Random

class TextureBundle {
    val asphalt: Int = TextureFactory.createAsphaltTexture()
    val asphaltRoad: Int = TextureFactory.createMarkedRoadTexture()
    val grass: Int = TextureFactory.createAutumnGrassTexture()
    val concrete: Int = TextureFactory.createConcreteTexture()
    val buildingGlass: Int = TextureFactory.createGlassBuildingTexture()
    val buildingBrick: Int = TextureFactory.createBrickBuildingTexture()
    val buildingIndustrial: Int = TextureFactory.createIndustrialTexture()
    val white: Int = TextureFactory.createSolidWhiteTexture()
    val softBlob: Int = TextureFactory.createSoftCircleTexture()

    fun release() {
        GLES30.glDeleteTextures(
            9,
            intArrayOf(
                asphalt, asphaltRoad, grass, concrete,
                buildingGlass, buildingBrick, buildingIndustrial,
                white, softBlob
            ),
            0
        )
    }
}

/**
 * Ultra-fast procedural texture generator using direct IntArray pixel buffers.
 * Completes all 9 mipmapped textures in ~5-15ms on CPU/emulator so GLSurfaceView
 * swaps its first frame immediately without triggering SurfaceSyncGroup timeouts.
 */
object TextureFactory {

    private fun uploadBitmap(bmp: Bitmap, repeat: Boolean = true): Int {
        val tex = IntArray(1)
        GLES30.glGenTextures(1, tex, 0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, tex[0])
        val wrap = if (repeat) GLES30.GL_REPEAT else GLES30.GL_CLAMP_TO_EDGE
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, wrap)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, wrap)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR_MIPMAP_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        GLUtils.texImage2D(GLES30.GL_TEXTURE_2D, 0, bmp, 0)
        GLES30.glGenerateMipmap(GLES30.GL_TEXTURE_2D)
        bmp.recycle()
        return tex[0]
    }

    private fun hashNoise(x: Int, y: Int, seed: Int): Int {
        var h = (x * 374761393 + y * 668265263 + seed * 1442695041)
        h = (h xor (h ushr 13)) * 1274126177
        return (h xor (h ushr 16)) and 0xFF
    }

    fun createSolidWhiteTexture(): Int {
        val bmp = Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(Color.WHITE)
        return uploadBitmap(bmp, repeat = true)
    }

    fun createSoftCircleTexture(): Int {
        val size = 64
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = RadialGradient(
            size / 2f, size / 2f, size / 2f,
            intArrayOf(
                Color.argb(255, 255, 255, 255),
                Color.argb(195, 255, 255, 255),
                Color.argb(55, 255, 255, 255),
                Color.argb(0, 255, 255, 255)
            ),
            floatArrayOf(0f, 0.45f, 0.78f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawRect(0f, 0f, size.toFloat(), size.toFloat(), p)
        return uploadBitmap(bmp, repeat = false)
    }

    fun createAsphaltTexture(): Int {
        val size = 128
        val pixels = IntArray(size * size)
        for (y in 0 until size) {
            val seamY = (y == 46 || y == 47)
            for (x in 0 until size) {
                val n = hashNoise(x, y, 42)
                var v = 42 + (n % 26)
                if (seamY || x == 70) v -= 14
                v = v.coerceIn(18, 90)
                pixels[y * size + x] = Color.rgb(v + 2, v, v - 2)
            }
        }
        val bmp = Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
        return uploadBitmap(bmp)
    }

    fun createMarkedRoadTexture(): Int {
        val size = 256
        val pixels = IntArray(size * size)
        for (y in 0 until size) {
            val dash = (y % 64) in 10..42
            for (x in 0 until size) {
                val n = hashNoise(x, y, 108)
                var v = 38 + (n % 22)
                // Dark tire wear bands
                if (x in 40..58 || x in 78..96 || x in 158..176 || x in 196..214) {
                    v -= 10
                }
                var col = Color.rgb(v + 1, v, v - 2)
                // Outer white shoulder lines
                if (x in 9..13 || x in 242..246) {
                    col = Color.rgb(225, 215, 195)
                } else if (x in 123..125 || x in 130..132) {
                    // Double amber center line
                    col = Color.rgb(238, 168, 48)
                } else if (dash && (x in 67..69 || x in 186..188)) {
                    // Dashed white lane dividers
                    col = Color.rgb(218, 210, 192)
                }
                pixels[y * size + x] = col
            }
        }
        val bmp = Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
        return uploadBitmap(bmp)
    }

    fun createAutumnGrassTexture(): Int {
        val size = 128
        val pixels = IntArray(size * size)
        for (y in 0 until size) {
            for (x in 0 until size) {
                val n = hashNoise(x, y, 77)
                val n2 = hashNoise(x / 2, y / 2, 13)
                val r: Int
                val g: Int
                val b: Int
                when {
                    n2 > 220 -> { // Fallen amber leaves
                        r = 148 + (n % 28)
                        g = 92 + (n % 20)
                        b = 36 + (n % 14)
                    }
                    n2 > 165 -> { // Dry golden grass
                        r = 118 + (n % 24)
                        g = 98 + (n % 20)
                        b = 44 + (n % 12)
                    }
                    else -> { // Muted autumn olive turf
                        r = 88 + (n % 20)
                        g = 84 + (n % 20)
                        b = 42 + (n % 12)
                    }
                }
                pixels[y * size + x] = Color.rgb(r, g, b)
            }
        }
        val bmp = Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
        return uploadBitmap(bmp)
    }

    fun createConcreteTexture(): Int {
        val size = 128
        val pixels = IntArray(size * size)
        for (y in 0 until size) {
            val seamY = (y == 63 || y == 64 || y == 0)
            for (x in 0 until size) {
                val seamX = (x == 63 || x == 64 || x == 0)
                val n = hashNoise(x, y, 12)
                var v = 142 + (n % 24)
                if (seamX || seamY) v -= 32
                pixels[y * size + x] = Color.rgb(v, v - 8, v - 18)
            }
        }
        val bmp = Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
        return uploadBitmap(bmp)
    }

    fun createGlassBuildingTexture(): Int {
        val size = 128
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(66, 72, 82))
        val p = Paint()
        val cols = 6
        val rows = 10
        val cw = size / cols.toFloat()
        val rh = size / rows.toFloat()
        val rng = Random(5)
        for (r in 0 until rows) {
            for (col in 0 until cols) {
                val x = col * cw + 2f
                val y = r * rh + 2f
                val w = cw - 4f
                val h = rh - 3.5f
                val lit = rng.nextFloat()
                p.shader = if (lit > 0.72f) {
                    LinearGradient(
                        x, y, x, y + h,
                        Color.rgb(245, 200, 118), Color.rgb(185, 132, 68),
                        Shader.TileMode.CLAMP
                    )
                } else {
                    LinearGradient(
                        x, y, x, y + h,
                        Color.rgb(92, 110, 128), Color.rgb(42, 54, 68),
                        Shader.TileMode.CLAMP
                    )
                }
                c.drawRect(x, y, x + w, y + h, p)
            }
        }
        p.shader = null
        p.color = Color.rgb(138, 126, 112)
        for (r in 0..rows) {
            val y = r * rh
            c.drawRect(0f, y - 0.8f, size.toFloat(), y + 0.8f, p)
        }
        return uploadBitmap(bmp)
    }

    fun createBrickBuildingTexture(): Int {
        val size = 128
        val pixels = IntArray(size * size)
        for (y in 0 until size) {
            val mortarY = (y % 6 == 0)
            val rowOff = if ((y / 6) % 2 == 0) 0 else 8
            for (x in 0 until size) {
                val mortarX = ((x + rowOff) % 16 == 0)
                val n = hashNoise(x, y, 29)
                pixels[y * size + x] = if (mortarY || mortarX) {
                    Color.rgb(112, 88, 72)
                } else {
                    val r = 126 + (n % 26)
                    Color.rgb(r, (r * 0.68f).toInt(), (r * 0.48f).toInt())
                }
            }
        }
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        bmp.setPixels(pixels, 0, size, 0, 0, size, size)
        val c = Canvas(bmp)
        val p = Paint()
        val rng = Random(29)
        val cols = 4
        val rows = 6
        val cw = size / cols.toFloat()
        val rh = size / rows.toFloat()
        for (r in 0 until rows) {
            for (col in 0 until cols) {
                val x = col * cw + 6f
                val y = r * rh + 4.5f
                val w = cw - 12f
                val h = rh - 9f
                p.color = Color.rgb(208, 192, 168)
                c.drawRect(x - 1.5f, y - 1.5f, x + w + 1.5f, y + h + 1.5f, p)
                p.color = if (rng.nextFloat() > 0.68f) Color.rgb(242, 194, 112) else Color.rgb(48, 56, 66)
                c.drawRect(x, y, x + w, y + h, p)
                p.color = Color.rgb(190, 178, 158)
                c.drawRect(x + w * 0.47f, y, x + w * 0.53f, y + h, p)
            }
        }
        return uploadBitmap(bmp)
    }

    fun createIndustrialTexture(): Int {
        val size = 128
        val pixels = IntArray(size * size)
        for (y in 0 until size) {
            val hazard = y in 98..106
            for (x in 0 until size) {
                if (hazard) {
                    val stripe = ((x + y) / 7) % 2 == 0
                    pixels[y * size + x] = if (stripe) Color.rgb(218, 152, 42) else Color.rgb(40, 38, 36)
                } else {
                    val rib = (x % 6) < 3
                    val v = if (rib) 122 else 90
                    val n = (hashNoise(x, y, 5) % 10) - 5
                    val cv = (v + n).coerceIn(50, 160)
                    pixels[y * size + x] = Color.rgb(cv + 4, cv, cv - 6)
                }
            }
        }
        val bmp = Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
        return uploadBitmap(bmp)
    }
}
