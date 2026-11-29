// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.asr

import java.io.File
import java.io.InputStream
import java.security.MessageDigest

object Checksum {
    fun sha256(file: File): String = file.inputStream().use { sha256(it) }

    fun sha256(stream: InputStream): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buf = ByteArray(1024 * 256)
        while (true) {
            val n = stream.read(buf)
            if (n <= 0) break
            digest.update(buf, 0, n)
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    fun matches(file: File, expected: String, size: Long): Boolean {
        if (!file.isFile || file.length() != size) return false
        return sha256(file).equals(expected, ignoreCase = true)
    }
}
