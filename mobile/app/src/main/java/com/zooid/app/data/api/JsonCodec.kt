package com.zooid.app.data.api

/**
 * Harici kütüphane veya Android SDK bağımlılığı olmadan (hem Android hem JVM testlerinde çalışan)
 * güvenli JSON serileştirme ve özyinelemeli (recursive-descent) JSON ayrıştırma yardımcısı.
 */
object JsonCodec {

    private const val CONTROL_CHAR_THRESHOLD: Int = 0x20
    private const val UNICODE_HEX_LENGTH: Int = 4

    /**
     * Anahtar-değer çiftlerinden kaçış karakterleri korunmuş geçerli JSON nesne metni üretir.
     */
    fun BuildObject(vararg fields: Pair<String, Any?>): String {
        val orderedMap = LinkedHashMap<String, Any?>(fields.size)
        for ((fieldKey, fieldValue) in fields) {
            orderedMap[fieldKey] = fieldValue
        }
        return SerializeValue(orderedMap)
    }

    /**
     * Herhangi bir Kotlin değerini geçerli JSON metnine dönüştürür.
     */
    fun SerializeValue(value: Any?): String {
        val builder = StringBuilder()
        AppendSerialized(value, builder)
        return builder.toString()
    }

    private fun AppendSerialized(value: Any?, builder: StringBuilder) {
        when (value) {
            null -> builder.append("null")
            is Boolean -> builder.append(if (value) "true" else "false")
            is Number -> {
                val doubleValue = value.toDouble()
                if (!doubleValue.isFinite()) {
                    builder.append("null")
                } else {
                    builder.append(value.toString())
                }
            }
            is String -> AppendEscapedString(value, builder)
            is Map<*, *> -> {
                builder.append('{')
                var firstEntry = true
                for ((rawKey, rawEntryValue) in value) {
                    if (rawKey == null) continue
                    if (!firstEntry) {
                        builder.append(',')
                    }
                    firstEntry = false
                    AppendEscapedString(rawKey.toString(), builder)
                    builder.append(':')
                    AppendSerialized(rawEntryValue, builder)
                }
                builder.append('}')
            }
            is Iterable<*> -> {
                builder.append('[')
                var firstItem = true
                for (elementItem in value) {
                    if (!firstItem) {
                        builder.append(',')
                    }
                    firstItem = false
                    AppendSerialized(elementItem, builder)
                }
                builder.append(']')
            }
            else -> AppendEscapedString(value.toString(), builder)
        }
    }

    private fun AppendEscapedString(rawString: String, builder: StringBuilder) {
        builder.append('"')
        val textLength = rawString.length
        for (charIndex in 0 until textLength) {
            val currentChar = rawString[charIndex]
            when (currentChar) {
                '"' -> builder.append("\\\"")
                '\\' -> builder.append("\\\\")
                '\b' -> builder.append("\\b")
                '\u000C' -> builder.append("\\f")
                '\n' -> builder.append("\\n")
                '\r' -> builder.append("\\r")
                '\t' -> builder.append("\\t")
                else -> {
                    if (currentChar.code < CONTROL_CHAR_THRESHOLD) {
                        builder.append("\\u")
                        builder.append(currentChar.code.toString(16).padStart(UNICODE_HEX_LENGTH, '0'))
                    } else {
                        builder.append(currentChar)
                    }
                }
            }
        }
        builder.append('"')
    }

    /**
     * Ham JSON metnini Kotlin Map/List/String/Number/Boolean/null yapısına ayrıştırır.
     * Geçersiz veya eksik JSON dizgelerinde istisna fırlatmadan null döner.
     */
    fun ParseValue(rawText: String): Any? {
        if (rawText.isBlank()) return null
        return try {
            val reader = JsonTokenReader(rawText)
            reader.SkipWhitespace()
            if (reader.IsAtEnd()) null else reader.ReadValue()
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Ham JSON metnini kök nesne sözlüğü olarak ayrıştırır.
     */
    @Suppress("UNCHECKED_CAST")
    fun ParseObject(rawText: String): Map<String, Any?> {
        val parsed = ParseValue(rawText)
        return (parsed as? Map<String, Any?>) ?: emptyMap()
    }

    private class JsonTokenReader(private val sourceText: String) {
        private var cursorPosition: Int = 0
        private val totalLength: Int = sourceText.length

        fun IsAtEnd(): Boolean = cursorPosition >= totalLength

        fun SkipWhitespace() {
            while (cursorPosition < totalLength) {
                val currentChar = sourceText[cursorPosition]
                if (currentChar == ' ' || currentChar == '\t' || currentChar == '\n' || currentChar == '\r') {
                    cursorPosition++
                } else {
                    break
                }
            }
        }

        fun ReadValue(): Any? {
            SkipWhitespace()
            if (IsAtEnd()) return null
            return when (val currentChar = sourceText[cursorPosition]) {
                '{' -> ReadObject()
                '[' -> ReadArray()
                '"' -> ReadString()
                't', 'f' -> ReadBoolean()
                'n' -> ReadNull()
                else -> {
                    if (currentChar == '-' || currentChar in '0'..'9') {
                        ReadNumber()
                    } else {
                        throw IllegalArgumentException("Beklenmeyen JSON karakteri: $currentChar")
                    }
                }
            }
        }

        private fun ReadObject(): Map<String, Any?> {
            val resultMap = LinkedHashMap<String, Any?>()
            cursorPosition++ // '{' atla
            SkipWhitespace()
            if (!IsAtEnd() && sourceText[cursorPosition] == '}') {
                cursorPosition++
                return resultMap
            }

            while (!IsAtEnd()) {
                SkipWhitespace()
                if (IsAtEnd() || sourceText[cursorPosition] == '}') {
                    if (!IsAtEnd()) cursorPosition++
                    break
                }
                if (sourceText[cursorPosition] != '"') {
                    throw IllegalArgumentException("JSON anahtarı tırnakla başlamalıdır.")
                }
                val entryKey = ReadString()
                SkipWhitespace()
                if (IsAtEnd() || sourceText[cursorPosition] != ':') {
                    throw IllegalArgumentException("JSON anahtarından sonra ':' bekleniyor.")
                }
                cursorPosition++ // ':' atla
                val entryValue = ReadValue()
                resultMap[entryKey] = entryValue

                SkipWhitespace()
                if (!IsAtEnd() && sourceText[cursorPosition] == ',') {
                    cursorPosition++
                } else if (!IsAtEnd() && sourceText[cursorPosition] == '}') {
                    cursorPosition++
                    break
                } else {
                    break
                }
            }
            return resultMap
        }

        private fun ReadArray(): List<Any?> {
            val resultList = ArrayList<Any?>()
            cursorPosition++ // '[' atla
            SkipWhitespace()
            if (!IsAtEnd() && sourceText[cursorPosition] == ']') {
                cursorPosition++
                return resultList
            }

            while (!IsAtEnd()) {
                SkipWhitespace()
                if (!IsAtEnd() && sourceText[cursorPosition] == ']') {
                    cursorPosition++
                    break
                }
                val itemValue = ReadValue()
                resultList.add(itemValue)

                SkipWhitespace()
                if (!IsAtEnd() && sourceText[cursorPosition] == ',') {
                    cursorPosition++
                } else if (!IsAtEnd() && sourceText[cursorPosition] == ']') {
                    cursorPosition++
                    break
                } else {
                    break
                }
            }
            return resultList
        }

        private fun ReadString(): String {
            cursorPosition++ // açılış '"' atla
            val stringBuilder = StringBuilder()
            while (cursorPosition < totalLength) {
                val currentChar = sourceText[cursorPosition++]
                if (currentChar == '"') {
                    return stringBuilder.toString()
                }
                if (currentChar == '\\' && cursorPosition < totalLength) {
                    val escapedChar = sourceText[cursorPosition++]
                    when (escapedChar) {
                        '"' -> stringBuilder.append('"')
                        '\\' -> stringBuilder.append('\\')
                        '/' -> stringBuilder.append('/')
                        'b' -> stringBuilder.append('\b')
                        'f' -> stringBuilder.append('\u000C')
                        'n' -> stringBuilder.append('\n')
                        'r' -> stringBuilder.append('\r')
                        't' -> stringBuilder.append('\t')
                        'u' -> {
                            if (cursorPosition + UNICODE_HEX_LENGTH <= totalLength) {
                                val hexSlice = sourceText.substring(cursorPosition, cursorPosition + UNICODE_HEX_LENGTH)
                                val codePoint = hexSlice.toIntOrNull(16)
                                if (codePoint != null) {
                                    stringBuilder.append(codePoint.toChar())
                                }
                                cursorPosition += UNICODE_HEX_LENGTH
                            }
                        }
                        else -> stringBuilder.append(escapedChar)
                    }
                } else {
                    stringBuilder.append(currentChar)
                }
            }
            return stringBuilder.toString()
        }

        private fun ReadBoolean(): Boolean {
            return if (sourceText.startsWith("true", cursorPosition)) {
                cursorPosition += 4
                true
            } else if (sourceText.startsWith("false", cursorPosition)) {
                cursorPosition += 5
                false
            } else {
                throw IllegalArgumentException("Geçersiz boolean değeri")
            }
        }

        private fun ReadNull(): Any? {
            if (sourceText.startsWith("null", cursorPosition)) {
                cursorPosition += 4
                return null
            }
            throw IllegalArgumentException("Geçersiz null değeri")
        }

        private fun ReadNumber(): Number {
            val startIndex = cursorPosition
            if (sourceText[cursorPosition] == '-') {
                cursorPosition++
            }
            var hasDecimalOrExponent = false
            while (cursorPosition < totalLength) {
                val currentChar = sourceText[cursorPosition]
                if (currentChar in '0'..'9') {
                    cursorPosition++
                } else if (currentChar == '.' || currentChar == 'e' || currentChar == 'E' || currentChar == '+' || currentChar == '-') {
                    if ((currentChar == '+' || currentChar == '-') && cursorPosition > startIndex) {
                        val prevChar = sourceText[cursorPosition - 1]
                        if (prevChar != 'e' && prevChar != 'E') break
                    }
                    hasDecimalOrExponent = true
                    cursorPosition++
                } else {
                    break
                }
            }
            val tokenString = sourceText.substring(startIndex, cursorPosition)
            return if (hasDecimalOrExponent) {
                tokenString.toDoubleOrNull() ?: 0.0
            } else {
                tokenString.toLongOrNull() ?: tokenString.toDoubleOrNull() ?: 0L
            }
        }
    }
}
