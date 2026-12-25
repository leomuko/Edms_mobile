package com.edmsplus.mobile.core.domain.security

/** RFC 6238 time-based one-time passwords with HMAC-SHA-1, in common Kotlin (no platform crypto). */
object Totp {
    fun generate(
        secret: ByteArray,
        epochSeconds: Long,
        digits: Int = 6,
        periodSeconds: Int = 30,
    ): String {
        require(digits in 6..9) { "digits must be 6 to 9" }
        val counter = epochSeconds / periodSeconds
        val message = ByteArray(8) { i -> (counter shr (56 - 8 * i)).toByte() }
        val hash = hmacSha1(secret, message)
        val offset = hash[hash.size - 1].toInt() and 0x0f
        val binary = ((hash[offset].toInt() and 0x7f) shl 24) or
            ((hash[offset + 1].toInt() and 0xff) shl 16) or
            ((hash[offset + 2].toInt() and 0xff) shl 8) or
            (hash[offset + 3].toInt() and 0xff)
        var modulus = 1
        repeat(digits) { modulus *= 10 }
        return (binary % modulus).toString().padStart(digits, '0')
    }

    /** Seconds until the current code changes. */
    fun secondsRemaining(epochSeconds: Long, periodSeconds: Int = 30): Int =
        periodSeconds - (epochSeconds % periodSeconds).toInt()

    internal fun hmacSha1(key: ByteArray, message: ByteArray): ByteArray {
        val blockSize = 64
        val k = if (key.size > blockSize) Sha1.digest(key) else key
        val padded = ByteArray(blockSize).also { k.copyInto(it) }
        val inner = ByteArray(blockSize) { (padded[it].toInt() xor 0x36).toByte() }
        val outer = ByteArray(blockSize) { (padded[it].toInt() xor 0x5c).toByte() }
        return Sha1.digest(outer + Sha1.digest(inner + message))
    }
}

/** RFC 4648 Base32, the format of authenticator secrets. */
object Base32 {
    private const val ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"

    fun decode(text: String): ByteArray {
        val clean = text.uppercase().filter { it != '=' && !it.isWhitespace() && it != '-' }
        val out = ArrayList<Byte>()
        var buffer = 0
        var bits = 0
        for (c in clean) {
            val v = ALPHABET.indexOf(c)
            require(v >= 0) { "Not a Base32 character: $c" }
            buffer = (buffer shl 5) or v
            bits += 5
            if (bits >= 8) {
                bits -= 8
                out += ((buffer shr bits) and 0xff).toByte()
            }
        }
        return out.toByteArray()
    }
}

internal object Sha1 {
    fun digest(data: ByteArray): ByteArray {
        var h0 = 0x67452301
        var h1 = 0xEFCDAB89L.toInt()
        var h2 = 0x98BADCFEL.toInt()
        var h3 = 0x10325476
        var h4 = 0xC3D2E1F0L.toInt()

        val paddedLength = ((data.size + 9 + 63) / 64) * 64
        val buf = ByteArray(paddedLength)
        data.copyInto(buf)
        buf[data.size] = 0x80.toByte()
        val bitLength = data.size.toLong() * 8
        for (i in 0 until 8) buf[paddedLength - 1 - i] = (bitLength shr (8 * i)).toByte()

        val w = IntArray(80)
        for (chunk in 0 until paddedLength step 64) {
            for (i in 0 until 16) {
                val j = chunk + i * 4
                w[i] = ((buf[j].toInt() and 0xff) shl 24) or ((buf[j + 1].toInt() and 0xff) shl 16) or
                    ((buf[j + 2].toInt() and 0xff) shl 8) or (buf[j + 3].toInt() and 0xff)
            }
            for (i in 16 until 80) w[i] = (w[i - 3] xor w[i - 8] xor w[i - 14] xor w[i - 16]).rotateLeft(1)
            var a = h0
            var b = h1
            var c = h2
            var d = h3
            var e = h4
            for (i in 0 until 80) {
                val f: Int
                val k: Int
                when {
                    i < 20 -> { f = (b and c) or (b.inv() and d); k = 0x5A827999 }
                    i < 40 -> { f = b xor c xor d; k = 0x6ED9EBA1 }
                    i < 60 -> { f = (b and c) or (b and d) or (c and d); k = 0x8F1BBCDCL.toInt() }
                    else -> { f = b xor c xor d; k = 0xCA62C1D6L.toInt() }
                }
                val temp = a.rotateLeft(5) + f + e + k + w[i]
                e = d
                d = c
                c = b.rotateLeft(30)
                b = a
                a = temp
            }
            h0 += a
            h1 += b
            h2 += c
            h3 += d
            h4 += e
        }
        val out = ByteArray(20)
        intArrayOf(h0, h1, h2, h3, h4).forEachIndexed { index, h ->
            for (i in 0 until 4) out[index * 4 + i] = (h shr (24 - 8 * i)).toByte()
        }
        return out
    }
}
