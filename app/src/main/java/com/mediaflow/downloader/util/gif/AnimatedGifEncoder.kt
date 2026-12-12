package com.mediaflow.downloader.util.gif

import android.graphics.Bitmap
import android.graphics.Color
import java.io.IOException
import java.io.OutputStream

class AnimatedGifEncoder {

    private var width = 0
    private var height = 0
    private var transparent: Int? = null
    private var transIndex = 0
    private var repeat = 0 // 0 = infinite loop
    private var delay = 100 // 100ms = 10fps
    private var started = false
    private var out: OutputStream? = null
    private var image: Bitmap? = null
    private var pixels: ByteArray? = null
    private var indexedPixels: ByteArray? = null
    private var colorDepth = 8
    private var colorTab: ByteArray? = null
    private val usedEntry = BooleanArray(256)
    private var palSize = 7
    private var dispose = -1 // -1 = no action
    private var closeStream = false
    private var firstFrame = true
    private var sizeSet = false
    private var sample = 10 // default sample quality

    fun setDelay(ms: Int) {
        delay = ms
    }

    fun setFrameRate(fps: Float) {
        if (fps > 0f) {
            delay = (1000f / fps).toInt()
        }
    }

    fun setDispose(code: Int) {
        if (code >= 0) dispose = code
    }

    fun setRepeat(iter: Int) {
        if (iter >= 0) repeat = iter
    }

    fun setTransparent(color: Int?) {
        transparent = color
    }

    fun setQuality(quality: Int) {
        sample = if (quality < 1) 1 else quality
    }

    fun setSize(w: Int, h: Int) {
        width = w
        height = h
        if (width < 1) width = 320
        if (height < 1) height = 240
        sizeSet = true
    }

    fun start(os: OutputStream): Boolean {
        out = os
        closeStream = false
        val ok = try {
            writeString("GIF89a")
            true
        } catch (_: IOException) {
            false
        }
        started = ok
        return ok
    }

    fun addFrame(im: Bitmap): Boolean {
        if (!started || out == null) return false
        try {
            if (!sizeSet) {
                setSize(im.width, im.height)
            }
            image = im
            getImagePixels()
            analyzeColors()
            if (firstFrame) {
                writeLSD()
                writePalette()
                if (repeat >= 0) {
                    writeNetscapeExt()
                }
            }
            writeGraphicCtrlExt()
            writeImageDesc()
            if (!firstFrame) {
                writePalette()
            }
            writePixels()
            firstFrame = false
            return true
        } catch (_: IOException) {
            return false
        }
    }

    fun finish(): Boolean {
        if (!started) return false
        started = false
        var ok = true
        try {
            out?.write(0x3b) // gif trailer
            out?.flush()
            if (closeStream) {
                out?.close()
            }
        } catch (_: IOException) {
            ok = false
        }
        transIndex = 0
        out = null
        image = null
        pixels = null
        indexedPixels = null
        colorTab = null
        closeStream = false
        firstFrame = true
        return ok
    }

    private fun analyzeColors() {
        val len = pixels!!.size
        val nPix = len / 3
        indexedPixels = ByteArray(nPix)
        val nq = NeuQuant(pixels!!, len, sample)
        colorTab = nq.process()

        var k = 0
        for (i in 0 until nPix) {
            val index = nq.inxsearch(
                pixels!![k++].toInt() and 0xff,
                pixels!![k++].toInt() and 0xff,
                pixels!![k++].toInt() and 0xff
            )
            usedEntry[index] = true
            indexedPixels!![i] = index.toByte()
        }
        pixels = null
        colorDepth = 8
        palSize = 7

        transparent?.let { trans ->
            transIndex = findClosest(trans)
        }
    }

    private fun findClosest(c: Int): Int {
        if (colorTab == null) return 0
        val r = Color.red(c)
        val g = Color.green(c)
        val b = Color.blue(c)
        var minpos = 0
        var dmin = 256 * 256 * 256
        val len = colorTab!!.size
        var i = 0
        while (i < len) {
            val dr = r - (colorTab!![i++].toInt() and 0xff)
            val dg = g - (colorTab!![i++].toInt() and 0xff)
            val db = b - (colorTab!![i].toInt() and 0xff)
            val d = dr * dr + dg * dg + db * db
            val index = i / 3
            if (usedEntry[index] && d < dmin) {
                dmin = d
                minpos = index
            }
            i++
        }
        return minpos
    }

    private fun getImagePixels() {
        val w = image!!.width
        val h = image!!.height
        if (w != width || h != height) {
            val temp = Bitmap.createScaledBitmap(image!!, width, height, true)
            image = temp
        }
        val intPixels = IntArray(width * height)
        image!!.getPixels(intPixels, 0, width, 0, 0, width, height)

        pixels = ByteArray(intPixels.size * 3)
        var count = 0
        for (i in intPixels.indices) {
            val color = intPixels[i]
            pixels!![count++] = (Color.blue(color) and 0xff).toByte()
            pixels!![count++] = (Color.green(color) and 0xff).toByte()
            pixels!![count++] = (Color.red(color) and 0xff).toByte()
        }
    }

    private fun writeGraphicCtrlExt() {
        out!!.write(0x21) // extension introducer
        out!!.write(0xf9) // GCE
        out!!.write(4) // data block size
        var transp: Int
        var disp: Int
        if (transparent == null) {
            transp = 0
            disp = 0
        } else {
            transp = 1
            disp = 2
        }
        if (dispose >= 0) {
            disp = dispose and 7
        }
        disp = disp shl 2

        out!!.write(disp or transp)
        writeShort(Math.round(delay / 10.0f)) // delay in 1/100s
        out!!.write(transIndex)
        out!!.write(0) // block terminator
    }

    private fun writeImageDesc() {
        out!!.write(0x2c) // image separator
        writeShort(0) // image left
        writeShort(0) // image top
        writeShort(width) // image width
        writeShort(height) // image height
        if (firstFrame) {
            out!!.write(0)
        } else {
            out!!.write(0x80 or palSize) // local color table
        }
    }

    private fun writeLSD() {
        writeShort(width)
        writeShort(height)
        out!!.write(0x80 or 0x70 or palSize) // global color table flag
        out!!.write(0) // background color index
        out!!.write(0) // pixel aspect ratio
    }

    private fun writeNetscapeExt() {
        out!!.write(0x21) // extension introducer
        out!!.write(0xff) // app extension
        out!!.write(11) // block size
        writeString("NETSCAPE2.0")
        out!!.write(3) // sub-block size
        out!!.write(1) // loop sub-block id
        writeShort(repeat) // loop count (0 = forever)
        out!!.write(0) // block terminator
    }

    private fun writePalette() {
        out!!.write(colorTab!!, 0, colorTab!!.size)
        val n = (3 * 256) - colorTab!!.size
        for (i in 0 until n) {
            out!!.write(0)
        }
    }

    private fun writePixels() {
        val encoder = LZWEncoder(width, height, indexedPixels!!, colorDepth)
        encoder.encode(out!!)
    }

    private fun writeShort(value: Int) {
        out!!.write(value and 0xff)
        out!!.write((value shr 8) and 0xff)
    }

    private fun writeString(s: String) {
        for (i in 0 until s.length) {
            out!!.write(s[i].code)
        }
    }
}

