package com.ricardofrango.firebook.auth.security

import com.ricardofrango.firebook.auth.domain.PasswordGenerator
import java.security.SecureRandom

/**
 * Temporary passwords: [LENGTH] characters from an alphabet without look-alikes (0/O, 1/l/I), so an
 * administrator can read one aloud or copy it by hand. 16 characters from 57 give about 93 bits.
 */
class SecurePasswordGenerator(private val random: SecureRandom = SecureRandom()) : PasswordGenerator {

    override fun generate(): String = buildString(LENGTH) {
        repeat(LENGTH) { append(ALPHABET[random.nextInt(ALPHABET.length)]) }
    }

    companion object {
        const val LENGTH = 16
        const val ALPHABET = "abcdefghijkmnopqrstuvwxyzABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    }
}
