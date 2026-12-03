package com.adresdefteri.app

internal fun normalizePhone(value: String): String {
    val digits = value.filter(Char::isDigit)
    return if (digits.length > 10) digits.takeLast(10) else digits
}
