package net.serlith.jet.util

import java.security.MessageDigest

fun sha256Hex(value: String): String {
    return MessageDigest.getInstance("SHA-256")
        .digest(value.toByteArray(Charsets.UTF_8))
        .toHexString()
}

fun constantTimeEquals(a: String, b: String): Boolean {
    return MessageDigest.isEqual(a.toByteArray(Charsets.UTF_8), b.toByteArray(Charsets.UTF_8))
}
