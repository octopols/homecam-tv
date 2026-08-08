package com.octopols.homecam.ui.settings

/** What a value is, which decides the keyboard it gets and what it will accept. */
enum class ValueKind { Text, Number, Address }

/**
 * Keeps an entry to the shape its field allows, as it is typed.
 *
 * Rejecting bad input afterwards is the wrong model for a remote. Every character costs a trip across an
 * on-screen keyboard, so a character that cannot lead anywhere should never land in the first place.
 */
fun ValueKind.coerce(entry: String): String = when (this) {
    ValueKind.Text -> entry
    ValueKind.Number -> entry.filter(Char::isDigit).take(MAX_PORT_DIGITS)
    ValueKind.Address -> asAddress(entry)
}

/**
 * An address, formatted as it is typed.
 *
 * Octets close themselves, so the dot never has to be found on the keyboard: three digits is a full octet,
 * and so is any digit that would carry the octet past 255 — typing `19216811` gives `192.168.1.1`. A dot is
 * still accepted for the addresses that need it, because nothing distinguishes `10.0.0.1` from `100.0.1`
 * until the viewer says where the first octet ends.
 */
private fun asAddress(entry: String): String {
    val octets = mutableListOf<String>()
    var current = ""

    for (character in entry) {
        if (octets.size == OCTET_COUNT) break
        when {
            character == '.' -> if (current.isNotEmpty()) {
                octets += current
                current = ""
            }

            character.isDigit() -> {
                val candidate = current + character
                when {
                    // A leading zero is the whole octet; 0 cannot begin a longer number.
                    current == "0" -> {
                        octets += current
                        current = character.toString()
                    }

                    candidate.toInt() > MAX_OCTET -> {
                        octets += current
                        current = character.toString()
                    }

                    candidate.length == OCTET_DIGITS -> {
                        octets += candidate
                        current = ""
                    }

                    else -> current = candidate
                }
            }
        }
    }

    if (current.isNotEmpty() && octets.size < OCTET_COUNT) octets += current
    val text = octets.joinToString(".")

    // A typed dot has to survive, or it cannot be seen and cannot be counted: joining finished octets alone
    // renders "192.168.1." as "192.168.1", so the next digits land back in the previous octet and 192.168.1.110
    // comes out as 192.168.111.0. Only an explicitly typed dot is kept — inventing one after an auto-advance
    // would make it undeletable, since backspacing to remove it would immediately re-add it.
    val separatorPending = entry.endsWith(".") && current.isEmpty() && octets.size in 1 until OCTET_COUNT
    return if (separatorPending) "$text." else text
}

/** Four octets, each present and in range. Anything less cannot reach a recorder. */
fun isAddress(entry: String): Boolean {
    val parts = entry.split(".")
    return parts.size == OCTET_COUNT && parts.all { part ->
        part.isNotEmpty() && part.toIntOrNull()?.let { it in 0..MAX_OCTET } == true
    }
}

private const val OCTET_COUNT = 4
private const val OCTET_DIGITS = 3
private const val MAX_OCTET = 255
private const val MAX_PORT_DIGITS = 5
