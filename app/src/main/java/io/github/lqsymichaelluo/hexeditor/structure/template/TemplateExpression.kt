package io.github.lqsymichaelluo.hexeditor.structure.template

import java.math.BigInteger

/** An integer expression compiled once when the JSON is loaded. */
class TemplateExpression private constructor(private val evaluateNode: ((String) -> BigInteger) -> BigInteger) {
    fun evaluate(resolve: (String) -> BigInteger): BigInteger = evaluateNode(resolve)

    companion object {
        private val token = Regex("""0[xX][\da-fA-F]+|0[bB][01]+|[0-9]+|[a-zA-Z_\$][\w.\$]*|&&|\|\||<<|>>|<=|>=|==|!=|[()+*/%~!&|^<>?:-]""")
        private val precedence = listOf(
            listOf("||"), listOf("&&"), listOf("|"), listOf("^"), listOf("&"),
            listOf("==", "!="), listOf("<", "<=", ">", ">="), listOf("<<", ">>"),
            listOf("+", "-"), listOf("*", "/", "%")
        ).flatMapIndexed { level, operators -> operators.map { it to level + 1 } }.toMap()

        fun constant(value: Long): TemplateExpression = TemplateExpression { BigInteger.valueOf(value) }

        fun compile(source: String): TemplateExpression {
            require(source.length in 1..1024) { "Invalid expression length" }
            val tokens = mutableListOf<String>()
            var index = 0
            while (index < source.length) {
                if (source[index].isWhitespace()) {
                    index++
                    continue
                }
                val match = requireNotNull(token.matchAt(source, index)) { "Invalid expression: $source" }
                tokens += match.value
                index += match.value.length
                require(tokens.size <= 128) { "Expression is too complex" }
            }
            val parser = ExpressionParser(tokens)
            val expression = parser.parse()
            require(parser.next == null) { "Unexpected token ${parser.next} in $source" }
            return expression
        }

        internal fun integer(text: String): BigInteger {
            val unsigned = text.removePrefix("-").removePrefix("+")
            val value = when {
                unsigned.startsWith("0x", true) -> BigInteger(unsigned.drop(2), 16)
                unsigned.startsWith("0b", true) -> BigInteger(unsigned.drop(2), 2)
                else -> BigInteger(unsigned, 10)
            }
            return checked(if (text.startsWith("-")) value.negate() else value)
        }

        private fun checked(value: BigInteger): BigInteger {
            require(value.bitLength() <= 64) { "Integer overflow" }
            return value
        }

        private fun Boolean.number() = if (this) BigInteger.ONE else BigInteger.ZERO

        private fun binary(operator: String, a: BigInteger, b: () -> BigInteger): BigInteger = checked(
            when (operator) {
                "||" -> (a.signum() != 0 || b().signum() != 0).number()
                "&&" -> (a.signum() != 0 && b().signum() != 0).number()
                "+" -> a + b()
                "-" -> a - b()
                "*" -> a * b()
                "/" -> a / b()
                "%" -> a % b()
                "|" -> a.or(b())
                "^" -> a.xor(b())
                "&" -> a.and(b())
                "<<" -> a.shiftLeft(shift(b()))
                ">>" -> a.shiftRight(shift(b()))
                "==" -> (a == b()).number()
                "!=" -> (a != b()).number()
                "<" -> (a < b()).number()
                "<=" -> (a <= b()).number()
                ">" -> (a > b()).number()
                ">=" -> (a >= b()).number()
                else -> error(operator)
            }
        )

        private fun shift(value: BigInteger): Int = value.intValueExact().also {
            require(it in 0..63) { "Shift must be between 0 and 63" }
        }

        private class ExpressionParser(private val tokens: List<String>) {
            private var index = 0
            val next get() = tokens.getOrNull(index)

            fun parse(): TemplateExpression {
                val condition = binaryExpression(1)
                if (next != "?") return condition
                index++
                val whenTrue = parse()
                require(tokens.getOrNull(index++) == ":") { "Missing ':' in conditional expression" }
                val whenFalse = parse()
                return TemplateExpression { resolve ->
                    if (condition.evaluate(resolve).signum() != 0) {
                        whenTrue.evaluate(resolve)
                    } else {
                        whenFalse.evaluate(resolve)
                    }
                }
            }

            private fun binaryExpression(minPrecedence: Int): TemplateExpression {
                var left = atom()
                while (true) {
                    val operator = next ?: break
                    val level = precedence[operator] ?: break
                    if (level < minPrecedence) break
                    index++
                    val right = binaryExpression(level + 1)
                    val previous = left
                    left = TemplateExpression { resolve ->
                        binary(operator, previous.evaluate(resolve)) { right.evaluate(resolve) }
                    }
                }
                return left
            }

            private fun atom(): TemplateExpression {
                val value = requireNotNull(tokens.getOrNull(index++)) { "Expected an operand" }
                return when (value) {
                    "(" -> parse().also {
                        require(tokens.getOrNull(index++) == ")") { "Missing closing parenthesis" }
                    }
                    "+", "-", "!", "~" -> {
                        val operand = atom()
                        TemplateExpression { resolve ->
                            val number = operand.evaluate(resolve)
                            checked(when (value) {
                                "-" -> number.negate()
                                "!" -> (number.signum() == 0).number()
                                "~" -> number.not()
                                else -> number
                            })
                        }
                    }
                    else -> when {
                        value.first().isDigit() -> TemplateExpression(integer(value).let { number -> { _ -> number } })
                        value.first().isLetter() || value.first() == '_' || value.first() == '$' ->
                            TemplateExpression { resolve -> resolve(value) }
                        else -> throw IllegalArgumentException("Expected an operand, found $value")
                    }
                }
            }
        }
    }
}
