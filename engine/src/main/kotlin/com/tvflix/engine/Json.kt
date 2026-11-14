package com.tvflix.engine

internal object Json {
    fun parse(text: String): Any? = Parser(text).parse()

    fun stringify(value: Any?): String = when (value) {
        null -> "null"
        is String -> quote(value)
        is Boolean, is Long, is Int -> value.toString()
        is Double -> {
            require(value.isFinite()) { "JSON does not support non-finite numbers" }
            value.toString()
        }
        is Float -> {
            require(value.isFinite()) { "JSON does not support non-finite numbers" }
            value.toString()
        }
        is Number -> value.toString()
        is Map<*, *> -> value.entries.joinToString(",", "{", "}") { (key, item) ->
            "${quote(key.toString())}:${stringify(item)}"
        }
        is Iterable<*> -> value.joinToString(",", "[", "]") { stringify(it) }
        is Array<*> -> value.joinToString(",", "[", "]") { stringify(it) }
        else -> throw IllegalArgumentException("Unsupported JSON value: ${value::class.java.name}")
    }

    fun quote(value: String): String = buildString {
        append('"')
        value.forEach { char ->
            when (char) {
                '"' -> append("\\\"")
                '\\' -> append("\\\\")
                '\b' -> append("\\b")
                '\u000C' -> append("\\f")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> if (char < ' ') {
                    append("\\u")
                    append(char.code.toString(16).padStart(4, '0'))
                } else {
                    append(char)
                }
            }
        }
        append('"')
    }

    private class Parser(private val text: String) {
        private var position = 0

        fun parse(): Any? {
            val value = readValue()
            skipWhitespace()
            require(position == text.length) { "Unexpected JSON content at $position" }
            return value
        }

        private fun readValue(): Any? {
            skipWhitespace()
            require(position < text.length) { "Unexpected end of JSON" }
            return when (text[position]) {
                '{' -> readObject()
                '[' -> readArray()
                '"' -> readString()
                't' -> readLiteral("true", true)
                'f' -> readLiteral("false", false)
                'n' -> readLiteral("null", null)
                else -> readNumber()
            }
        }

        private fun readObject(): Map<String, Any?> {
            expect('{')
            skipWhitespace()
            if (consume('}')) return emptyMap()
            val result = linkedMapOf<String, Any?>()
            while (true) {
                skipWhitespace()
                require(position < text.length && text[position] == '"') {
                    "Expected object key at $position"
                }
                val key = readString()
                skipWhitespace()
                expect(':')
                result[key] = readValue()
                skipWhitespace()
                if (consume('}')) return result
                expect(',')
            }
        }

        private fun readArray(): List<Any?> {
            expect('[')
            skipWhitespace()
            if (consume(']')) return emptyList()
            val result = mutableListOf<Any?>()
            while (true) {
                result += readValue()
                skipWhitespace()
                if (consume(']')) return result
                expect(',')
            }
        }

        private fun readString(): String {
            expect('"')
            val result = StringBuilder()
            while (position < text.length) {
                when (val char = text[position++]) {
                    '"' -> return result.toString()
                    '\\' -> {
                        require(position < text.length) { "Unfinished escape sequence" }
                        when (val escaped = text[position++]) {
                            '"', '\\', '/' -> result.append(escaped)
                            'b' -> result.append('\b')
                            'f' -> result.append('\u000C')
                            'n' -> result.append('\n')
                            'r' -> result.append('\r')
                            't' -> result.append('\t')
                            'u' -> {
                                require(position + 4 <= text.length) { "Unfinished unicode escape" }
                                val hex = text.substring(position, position + 4)
                                result.append(hex.toInt(16).toChar())
                                position += 4
                            }
                            else -> throw IllegalArgumentException("Invalid escape sequence: \\$escaped")
                        }
                    }
                    else -> {
                        require(char >= ' ') { "Unescaped control character in string" }
                        result.append(char)
                    }
                }
            }
            throw IllegalArgumentException("Unterminated JSON string")
        }

        private fun readNumber(): Any {
            val start = position
            if (consume('-') && position == text.length) {
                throw IllegalArgumentException("Invalid JSON number at $start")
            }
            if (consume('0')) {
                require(position == text.length || text[position] !in '0'..'9') {
                    "Leading zero in JSON number at $start"
                }
            } else {
                readDigits(required = true)
            }
            var integral = true
            if (consume('.')) {
                integral = false
                readDigits(required = true)
            }
            if (position < text.length && text[position] in "eE") {
                integral = false
                position++
                if (position < text.length && text[position] in "+-") position++
                readDigits(required = true)
            }
            val number = text.substring(start, position)
            require(number.isNotEmpty()) { "Expected JSON value at $start" }
            return if (integral) {
                number.toLongOrNull() ?: number.toDouble()
            } else {
                number.toDouble()
            }
        }

        private fun readDigits(required: Boolean) {
            val start = position
            while (position < text.length && text[position] in '0'..'9') position++
            require(!required || position > start) { "Expected digit at $position" }
        }

        private fun <T> readLiteral(literal: String, value: T): T {
            require(text.startsWith(literal, position)) { "Invalid JSON literal at $position" }
            position += literal.length
            return value
        }

        private fun skipWhitespace() {
            while (position < text.length && text[position] in " \t\r\n") position++
        }

        private fun expect(char: Char) {
            require(consume(char)) { "Expected '$char' at $position" }
        }

        private fun consume(char: Char): Boolean {
            if (position >= text.length || text[position] != char) return false
            position++
            return true
        }
    }
}

@Suppress("UNCHECKED_CAST")
internal fun Any?.asJsonObject(): Map<String, Any?> =
    this as? Map<String, Any?> ?: throw IllegalArgumentException("Expected JSON object")

internal fun Any?.asJsonArray(): List<Any?> =
    this as? List<Any?> ?: throw IllegalArgumentException("Expected JSON array")

internal fun Map<String, Any?>.jsonString(key: String, default: String = ""): String =
    this[key] as? String ?: default

internal fun Map<String, Any?>.jsonLong(key: String, default: Long = 0L): Long =
    (this[key] as? Number)?.toLong() ?: default
