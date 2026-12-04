package com.prismkeyboard.calculator

/**
 * A small, dependency-free arithmetic expression evaluator.
 *
 * Supports: + - * /, parentheses, decimal numbers and postfix percent (x% = x/100).
 * Implemented with a recursive-descent parser over a hand-written tokenizer.
 */
object ExpressionEvaluator {

    data class Result(val value: Double? = null, val error: String? = null) {
        fun isSuccess() = error == null && value != null
    }

    private enum class TokenType {
        NUMBER, PLUS, MINUS, STAR, SLASH, PERCENT,
        LPAREN, RPAREN, EOF
    }

    private data class Token(val type: TokenType, val value: Double = 0.0)

    private fun tokenize(expression: String): List<Token> {
        val tokens = mutableListOf<Token>()
        var i = 0
        while (i < expression.length) {
            val ch = expression[i]
            when {
                ch.isWhitespace() -> { i++ }
                ch == '+' -> { tokens.add(Token(TokenType.PLUS)); i++ }
                ch == '-' -> { tokens.add(Token(TokenType.MINUS)); i++ }
                ch == '*' -> { tokens.add(Token(TokenType.STAR)); i++ }
                ch == '/' -> { tokens.add(Token(TokenType.SLASH)); i++ }
                ch == '%' -> { tokens.add(Token(TokenType.PERCENT)); i++ }
                ch == '(' -> { tokens.add(Token(TokenType.LPAREN)); i++ }
                ch == ')' -> { tokens.add(Token(TokenType.RPAREN)); i++ }
                ch.isDigit() || ch == '.' -> {
                    val start = i
                    var seenDot = ch == '.'
                    i++
                    while (i < expression.length) {
                        val c = expression[i]
                        if (c.isDigit()) { i++ }
                        else if (c == '.' && !seenDot) { seenDot = true; i++ }
                        else break
                    }
                    val text = expression.substring(start, i)
                    tokens.add(Token(TokenType.NUMBER, text.toDoubleOrNull() ?: 0.0))
                }
                else -> throw IllegalArgumentException("Unexpected character: $ch")
            }
        }
        tokens.add(Token(TokenType.EOF))
        return tokens
    }

    private class Parser(private val tokens: List<Token>) {
        private var pos = 0
        private fun peek(): TokenType = tokens[pos].type
        private fun advance(): Token { val t = tokens[pos]; pos++; return t }
        private fun expect(type: TokenType) {
            if (peek() != type) throw IllegalArgumentException("Expected $type")
            advance()
        }

        fun parse(): Result = try {
            val value = parseExpression()
            expect(TokenType.EOF)
            Result(value = value)
        } catch (e: Exception) {
            Result(error = "Error")
        }

        private fun parseExpression(): Double {
            var value = parseTerm()
            while (peek() == TokenType.PLUS || peek() == TokenType.MINUS) {
                val op = advance()
                val rhs = parseTerm()
                value = if (op.type == TokenType.PLUS) value + rhs else value - rhs
            }
            return value
        }

        private fun parseTerm(): Double {
            var value = parseFactor()
            while (peek() == TokenType.STAR || peek() == TokenType.SLASH) {
                val op = advance()
                val rhs = parseFactor()
                value = when (op.type) {
                    TokenType.STAR -> value * rhs
                    TokenType.SLASH -> {
                        if (rhs == 0.0) throw ArithmeticException("Division by zero")
                        value / rhs
                    }
                    else -> value
                }
            }
            return value
        }

        private fun parseFactor(): Double {
            var value: Double
            when (peek()) {
                TokenType.NUMBER -> value = advance().value
                TokenType.LPAREN -> {
                    advance() // (
                    value = parseExpression()
                    expect(TokenType.RPAREN)
                }
                TokenType.MINUS -> {
                    advance() // unary minus
                    value = -parseFactor()
                }
                else -> throw IllegalArgumentException("Expected number or '('")
            }
            // Postfix percent: 50% -> 0.5
            while (peek() == TokenType.PERCENT) {
                advance()
                value /= 100.0
            }
            return value
        }
    }

    fun evaluate(expression: String): Result {
        if (expression.isBlank()) return Result(error = "Error")
        return try {
            Parser(tokenize(expression)).parse()
        } catch (e: Exception) {
            Result(error = "Error")
        }
    }
}
