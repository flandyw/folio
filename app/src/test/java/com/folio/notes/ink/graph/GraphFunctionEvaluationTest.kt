package com.folio.notes.ink.graph

import com.folio.notes.ink.graph.GraphFunction.Evaluation
import org.junit.Assert.assertEquals
import org.junit.Test

class GraphFunctionEvaluationTest {
    @Test fun evaluatesSignedDecimals() {
        assertEquals(Evaluation.Value(9.0), evaluate("x^2", "-3"))
        assertEquals(Evaluation.Value(2.5), evaluate("x", " +2.5 "))
        assertEquals(Evaluation.Value(0.5), evaluate("x", ".5"))
        assertEquals(Evaluation.Value(-0.5), evaluate("x", "−.5"))
        assertEquals(Evaluation.Value(2.0), evaluate("x", "2."))
    }

    @Test fun usesRadiansAndThePlotParser() {
        val result = evaluate("y = sin 2x", ".5") as Evaluation.Value
        assertEquals(kotlin.math.sin(1.0), result.y, 1e-12)
    }

    @Test fun normalizesNegativeZero() {
        assertEquals(Evaluation.Value(0.0), evaluate("-x", "0"))
    }

    @Test fun blankXDoesNotShowAnError() {
        assertEquals(Evaluation.Empty, evaluate("x", " "))
    }

    @Test fun rejectsInvalidAndNonFiniteXValues() {
        for (x in listOf("oops", "-", "1.2.3", "1e3", "NaN", "Infinity", "9".repeat(309))) {
            assertEquals(x, Evaluation.InvalidX, evaluate("x", x))
        }
    }

    @Test fun requiresAValidFunctionWhenXIsEntered() {
        assertEquals(Evaluation.InvalidFunction, evaluate("x +", "1"))
        assertEquals(Evaluation.InvalidFunction, evaluate("", "1"))
    }

    @Test fun distinguishesNonFiniteResultsFromInputErrors() {
        assertEquals(Evaluation.Undefined, evaluate("1/x", "0"))
        assertEquals(Evaluation.Undefined, evaluate("sqrt x", "-1"))
        assertEquals(Evaluation.Value(0.0), evaluate("sqrt x", "0"))
    }

    private fun evaluate(expression: String, x: String): Evaluation =
        GraphFunction.evaluate(GraphFunction.parse(expression), x)
}
