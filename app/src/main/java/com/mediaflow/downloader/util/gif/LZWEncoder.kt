package com.mediaflow.downloader.util.gif

import java.io.OutputStream

class LZWEncoder(
    private val imgW: Int,
    private val imgH: Int,
    private val pixAry: ByteArray,
    private val initCodeSize: Int
) {
    companion object {
        private const val BITS = 12
        private const val HSIZE = 5003
    }

    private var n_bits = 0
    private var maxbits = BITS
    private var maxcode = 0
    private var maxmaxcode = 1 shl BITS

    private val htab = IntArray(HSIZE)
    private val codetab = IntArray(HSIZE)
    private var hsize = HSIZE
    private var free_ent = 0
    private var clear_flg = false

    private var g_init_bits = 0
    private var ClearCode = 0
    private var EOFCode = 0

    private var cur_accum = 0
    private var cur_bits = 0

    private val masks = intArrayOf(
        0x0000, 0x0001, 0x0003, 0x0007, 0x000F,
        0x001F, 0x003F, 0x007F, 0x00FF, 0x01FF,
        0x03FF, 0x07FF, 0x0FFF, 0x1FFF, 0x3FFF,
        0x7FFF, 0xFFFF
    )

    private var a_count = 0
    private val accum = ByteArray(256)
    private var remaining = 0
    private var curPixel = 0

    private fun char_out(c: Byte, outs: OutputStream) {
        accum[a_count++] = c
        if (a_count >= 254) flush_char(outs)
    }

    private fun cl_block(outs: OutputStream) {
        cl_hash(hsize)
        free_ent = ClearCode + 2
        clear_flg = true
        output(ClearCode, outs)
    }

    private fun cl_hash(hsize: Int) {
        for (i in 0 until hsize) htab[i] = -1
    }

    private fun compress(init_bits: Int, outs: OutputStream) {
        g_init_bits = init_bits
        clear_flg = false
        n_bits = g_init_bits
        maxcode = (1 shl n_bits) - 1

        ClearCode = 1 shl (init_bits - 1)
        EOFCode = ClearCode + 1
        free_ent = ClearCode + 2

        a_count = 0
        var ent = nextPixel()
        var hshift = 0
        var fcode = hsize
        while (fcode < 65536) {
            hshift++
            fcode *= 2
        }
        hshift = 8 - hshift
        val hsize_reg = hsize
        cl_hash(hsize_reg)

        output(ClearCode, outs)

        var c = nextPixel()
        while (c != -1) {
            fcode = (c shl maxbits) + ent
            var i = (c shl hshift) xor ent
            if (htab[i] == fcode) {
                ent = codetab[i]
                c = nextPixel()
                continue
            } else if (htab[i] >= 0) {
                var disp = hsize_reg - i
                if (i == 0) disp = 1
                var dispFound = false
                while (true) {
                    i -= disp
                    if (i < 0) i += hsize_reg
                    if (htab[i] == fcode) {
                        ent = codetab[i]
                        dispFound = true
                        break
                    }
                    if (htab[i] < 0) break
                }
                if (dispFound) {
                    c = nextPixel()
                    continue
                }
            }
            output(ent, outs)
            ent = c
            if (free_ent < maxmaxcode) {
                codetab[i] = free_ent++
                htab[i] = fcode
            } else {
                cl_block(outs)
            }
            c = nextPixel()
        }
        output(ent, outs)
        output(EOFCode, outs)
    }

    fun encode(outs: OutputStream) {
        outs.write(initCodeSize)
        remaining = imgW * imgH
        curPixel = 0
        compress(initCodeSize + 1, outs)
        outs.write(0)
    }

    private fun flush_char(outs: OutputStream) {
        if (a_count > 0) {
            outs.write(a_count)
            outs.write(accum, 0, a_count)
            a_count = 0
        }
    }

    private fun nextPixel(): Int {
        if (remaining == 0) return -1
        remaining--
        return pixAry[curPixel++].toInt() and 0xff
    }

    private fun output(code: Int, outs: OutputStream) {
        cur_accum = cur_accum and masks[cur_bits]
        if (cur_bits > 0) cur_accum = cur_accum or (code shl cur_bits)
        else cur_accum = code

        cur_bits += n_bits

        while (cur_bits >= 8) {
            char_out((cur_accum and 0xff).toByte(), outs)
            cur_accum = cur_accum shr 8
            cur_bits -= 8
        }

        if (free_ent > maxcode || clear_flg) {
            if (clear_flg) {
                maxcode = (1 shl g_init_bits) - 1
                n_bits = g_init_bits
                clear_flg = false
            } else {
                n_bits++
                maxcode = if (n_bits == maxbits) maxmaxcode else (1 shl n_bits) - 1
            }
        }

        if (code == EOFCode) {
            while (cur_bits > 0) {
                char_out((cur_accum and 0xff).toByte(), outs)
                cur_accum = cur_accum shr 8
                cur_bits -= 8
            }
            flush_char(outs)
        }
    }
}

