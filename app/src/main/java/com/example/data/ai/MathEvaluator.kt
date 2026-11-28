package com.example.data.ai

import kotlin.math.pow

object MathEvaluator {

    fun tryEvaluateFromQuery(query: String): Double? {
        val cleaned = query.lowercase()
            .replace("calculate", "")
            .replace("compute", "")
            .replace("what is", "")
            .replace("solve", "")
            .replace("multiply", "*")
            .replace("times", "*")
            .replace("divided by", "/")
            .replace("plus", "+")
            .replace("minus", "-")
            .replace("x", "*")
            .replace("×", "*")
            .replace("÷", "/")
            .trim()

        val match = Regex("""[-+*/().\d\s^]+""").findAll(cleaned)
            .map { it.value.trim() }
            .filter { candidate ->
                candidate.any { it.isDigit() } &&
                    candidate.any { it == '+' || it == '-' || it == '*' || it == '/' || it == '^' }
            }
            .maxByOrNull { it.length } ?: return null

        return runCatching { evaluate(match) }.getOrNull()
    }

    fun evaluate(expression: String): Double {
        return object {
            var pos = -1
            var ch = 0

            fun nextChar() {
                ch = if (++pos < expression.length) expression[pos].code else -1
            }

            fun eat(charToEat: Int): Boolean {
                while (ch == ' '.code) nextChar()
                if (ch == charToEat) {
                    nextChar()
                    return true
                }
                return false
            }

            fun parse(): Double {
                nextChar()
                val x = parseExpression()
                if (pos < expression.length) throw IllegalArgumentException("Unexpected char")
                return x
            }

            fun parseExpression(): Double {
                var x = parseTerm()
                while (true) {
                    when {
                        eat('+'.code) -> x += parseTerm()
                        eat('-'.code) -> x -= parseTerm()
                        else -> return x
                    }
                }
            }

            fun parseTerm(): Double {
                var x = parseFactor()
                while (true) {
                    when {
                        eat('*'.code) -> x *= parseFactor()
                        eat('/'.code) -> {
                            val divisor = parseFactor()
                            if (divisor == 0.0) throw ArithmeticException("Division by zero")
                            x /= divisor
                        }
                        else -> return x
                    }
                }
            }

            fun parseFactor(): Double {
                if (eat('+'.code)) return parseFactor()
                if (eat('-'.code)) return -parseFactor()
                var x: Double
                val startPos = pos
                if (eat('('.code)) {
                    x = parseExpression()
                    if (!eat(')'.code)) throw IllegalArgumentException("Missing ')'")
                } else if ((ch in '0'.code..'9'.code) || ch == '.'.code) {
                    while ((ch in '0'.code..'9'.code) || ch == '.'.code) nextChar()
                    x = expression.substring(startPos, pos).toDouble()
                } else {
                    throw IllegalArgumentException("Unexpected token")
                }
                if (eat('^'.code)) x = x.pow(parseFactor())
                return x
            }
        }.parse()
    }
}
