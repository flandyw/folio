package com.folio.notes.ink.graph

import kotlin.math.PI
import kotlin.math.E

/**
 * A `y = f(x)` the graph tool plots over its axes, written the way a student types it:
 * `2x^2 - 3x + 1`, `sin 2x`, `e^-x`, `|x - 1|`, `ln(x)`, `sqrt x`. Juxtaposition multiplies, `^`
 * binds tighter than a leading minus (`-x^2` is `-(x^2)`) and than juxtaposition (`x^2(x+1)` is
 * `x²(x+1)`, so `e^2x` is `e²x`: write `e^(2x)`), and a function without brackets takes
 * the product that follows it (`sin 2x` is `sin(2x)`). Trigonometry is in radians; `log` is base
 * 10 and `ln` natural. Pure, so the smoke script runs it.
 */
class GraphFunction private constructor(private val f: (Double) -> Double) {
    operator fun invoke(x: Double): Double = f(x)

    sealed interface Evaluation {
        data object Empty : Evaluation
        data object InvalidX : Evaluation
        data object InvalidFunction : Evaluation
        data object Undefined : Evaluation
        data class Value(val y: Double) : Evaluation
    }

    companion object {
        const val MAX_LENGTH = 80

        /** The function [text] describes, or null when it is blank or cannot be read. */
        fun parse(text: String): GraphFunction? = runCatching { GraphFunction(Parser(text).parse()) }.getOrNull()

        /** Why [text] cannot be plotted, or null when it can (or is blank). */
        fun error(text: String): String? =
            if (text.isBlank()) null else runCatching { Parser(text).parse(); null }.getOrElse { it.message ?: "Can't read this" }

        fun evaluate(function: GraphFunction?, xText: String): Evaluation {
            val text = xText.trim().replace('−', '-')
            if (text.isEmpty()) return Evaluation.Empty
            if (!DECIMAL.matches(text)) return Evaluation.InvalidX
            val x = text.toDoubleOrNull()?.takeIf { it.isFinite() } ?: return Evaluation.InvalidX
            val y = function?.invoke(x) ?: return Evaluation.InvalidFunction
            if (!y.isFinite()) return Evaluation.Undefined
            return Evaluation.Value(if (y == 0.0) 0.0 else y)
        }

        private val DECIMAL = Regex("""[+-]?(?:[0-9]+(?:\.[0-9]*)?|\.[0-9]+)""")

        private val FUNCTIONS: Map<String, (Double) -> Double> = mapOf(
            "asin" to Math::asin, "acos" to Math::acos, "atan" to Math::atan,
            "sin" to Math::sin, "cos" to Math::cos, "tan" to Math::tan,
            "sqrt" to Math::sqrt, "abs" to Math::abs, "exp" to Math::exp,
            "ln" to Math::log, "log" to Math::log10
        )
        private val CONSTANTS = mapOf("pi" to PI, "π" to PI, "e" to E)
        /** Longest first, so `asin` is never read as `a` + `sin` and `exp` never as `e` + `xp`. */
        private val NAMES = (FUNCTIONS.keys + CONSTANTS.keys + "x").sortedByDescending { it.length }
        /** A pasted `y =` or `f(x) =`, spaced or not, before the expression itself. */
        private val PREFIX = Regex("""^(y|f\s*\(\s*x\s*\))\s*=\s*""")
    }

    private class Parser(source: String) {
        private val text = source.trim().lowercase().replaceFirst(PREFIX, "")
            .replace('×', '*').replace('÷', '/').replace('−', '-').replace('·', '*').replace("**", "^")
        private var at = 0

        fun parse(): (Double) -> Double {
            if (text.isEmpty()) fail("Type a function of x")
            if (text.length > MAX_LENGTH) fail("Too long")
            val f = expr()
            skip()
            if (at < text.length) fail("Unexpected '${text[at]}'")
            return f
        }

        private fun fail(why: String): Nothing = throw IllegalArgumentException(why)
        private fun skip() { while (at < text.length && text[at].isWhitespace()) at++ }
        private fun peek(): Char? { skip(); return text.getOrNull(at) }
        private fun eat(c: Char): Boolean = if (peek() == c) { at++; true } else false

        private fun expr(): (Double) -> Double {
            var left = term()
            while (true) {
                val l = left
                left = when {
                    eat('+') -> { val r = term(); { x -> l(x) + r(x) } }
                    eat('-') -> { val r = term(); { x -> l(x) - r(x) } }
                    else -> return left
                }
            }
        }

        private fun term(): (Double) -> Double {
            var left = unary()
            while (true) {
                val l = left
                left = when {
                    eat('*') -> { val r = unary(); { x -> l(x) * r(x) } }
                    eat('/') -> { val r = unary(); { x -> l(x) / r(x) } }
                    else -> return left
                }
            }
        }

        private fun unary(): (Double) -> Double = when {
            eat('-') -> { val v = unary(); { x -> -v(x) } }
            eat('+') -> unary()
            else -> product()
        }

        /** Juxtaposed factors: `2x`, `3sin x`, `(x+1)(x-2)`. */
        private fun product(): (Double) -> Double {
            var left = power()
            while (startsFactor()) { val l = left; val r = power(); left = { x -> l(x) * r(x) } }
            return left
        }

        private fun startsFactor(): Boolean {
            val c = peek() ?: return false
            return c.isDigit() || c == '.' || c == '(' || c == 'π' || c.isLetter()
        }

        private fun power(): (Double) -> Double {
            val base = primary()
            if (!eat('^')) return base
            val exponent = exponent()
            return { x -> Math.pow(base(x), exponent(x)) }
        }

        /** A signed power, not a whole product: `e^-x`, `x^2^3` (right to left), `x^(2x)`. */
        private fun exponent(): (Double) -> Double = when {
            eat('-') -> { val v = exponent(); { x -> -v(x) } }
            eat('+') -> exponent()
            else -> power()
        }

        private fun primary(): (Double) -> Double {
            val c = peek() ?: fail("Unfinished")
            if (c.isDigit() || c == '.') {
                val start = at
                while (at < text.length && (text[at].isDigit() || text[at] == '.')) at++
                val v = text.substring(start, at).toDoubleOrNull() ?: fail("Bad number")
                return { v }
            }
            if (eat('(')) { val v = expr(); if (!eat(')')) fail("Missing )"); return v }
            if (eat('|')) { val v = expr(); if (!eat('|')) fail("Missing |"); return { x -> Math.abs(v(x)) } }
            val name = NAMES.firstOrNull { text.startsWith(it, at) } ?: fail("Unknown '${text.drop(at).takeWhile { it.isLetter() }}'")
            at += name.length
            if (name == "x") return { x -> x }
            CONSTANTS[name]?.let { v -> return { v } }
            val fn = FUNCTIONS.getValue(name)
            // sin(x)^2 squares the sine; sin 2x takes the whole product as its argument.
            val arg = if (peek() == '(') primary() else if (peek() == '-') unary() else product()
            return { x -> fn(arg(x)) }
        }
    }
}
