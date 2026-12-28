/*
 * Catroid: An on-device visual programming system for Android devices
 * Copyright (C) 2010-2026 The Catrobat Team
 * (<http://developer.catrobat.org/credits>)
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Affero General Public License as
 * published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version.
 *
 * An additional term exception under section 7 of the GNU Affero
 * General Public License, version 3, is available at
 * http://developer.catrobat.org/license_additional_term
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU Affero General Public License for more details.
 *
 * You should have received a copy of the GNU Affero General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */
package org.catrobat.catroid.test.formulaeditor

import org.catrobat.catroid.content.Scope
import org.catrobat.catroid.content.Sprite
import org.catrobat.catroid.formulaeditor.FormulaElement
import org.catrobat.catroid.formulaeditor.FormulaElement.ElementType
import org.catrobat.catroid.formulaeditor.Operators
import org.junit.Assert.assertEquals
import org.junit.Test
import java.math.BigDecimal
import java.math.MathContext
import kotlin.random.Random

class FormulaArithmeticTest {
    private val scope = Scope(null, Sprite("sprite"), null)

    private fun interpret(left: String, operator: Operators, right: String): Double {
        val element = FormulaElement(
            ElementType.OPERATOR, operator.name, null,
            FormulaElement(ElementType.NUMBER, left, null), FormulaElement(ElementType.NUMBER, right, null)
        )
        assertEquals(element.interpretRecursive(scope), element.interpretRecursive(scope))
        return element.interpretRecursive(scope) as Double
    }

    /** How every calculation was done before whole numbers got a faster way. */
    private fun expected(left: String, operator: Operators, right: String): Double {
        val a = BigDecimal.valueOf(left.toDouble())
        val b = BigDecimal.valueOf(right.toDouble())
        return when (operator) {
            Operators.PLUS -> a.add(b, MathContext.DECIMAL128)
            Operators.MINUS -> a.subtract(b, MathContext.DECIMAL128)
            Operators.MULT -> a.multiply(b, MathContext.DECIMAL128)
            else -> if (b.signum() == 0) return Double.NaN else a.divide(b, MathContext.DECIMAL128)
        }.toDouble()
    }

    @Test
    fun `whole and decimal numbers have the same results as before`() {
        val random = Random(1)
        val numbers = listOf("0", "1", "-1", "3", "0.1", "0.2", "-0.0", "1000000000", "999999999", "1000000001") +
            List(60) { random.nextInt(-1_000_000_000, 1_000_000_000).toString() } +
            List(20) { random.nextInt(-100, 100).toString() } + List(20) { random.nextDouble(-50.0, 50.0).toString() }
        for (operator in listOf(Operators.PLUS, Operators.MINUS, Operators.MULT, Operators.DIVIDE)) {
            for (left in numbers) {
                for (right in numbers) {
                    assertEquals(
                        "$left $operator $right", expected(left, operator, right), interpret(left, operator, right), 0.0
                    )
                }
            }
        }
    }

    @Test
    fun `decimal numbers stay exact`() {
        assertEquals(0.3, interpret("0.1", Operators.PLUS, "0.2"), 0.0)
        assertEquals(Double.NaN, interpret("1", Operators.DIVIDE, "0"), 0.0)
        assertEquals(1024.0, interpret("2", Operators.POW, "10"), 0.0)
        assertEquals(1.0, interpret("2", Operators.EQUAL, "2.0"), 0.0)
        assertEquals(1.0, interpret("10", Operators.GREATER_THAN, "9"), 0.0)
    }

    @Test
    fun `a changed number is read again`() {
        val number = FormulaElement(ElementType.NUMBER, "1", null)
        val sum = FormulaElement(
            ElementType.OPERATOR, Operators.PLUS.name, null, number, FormulaElement(ElementType.NUMBER, "1", null)
        )
        assertEquals(2.0, sum.interpretRecursive(scope))

        number.replaceElement(ElementType.NUMBER, "5")

        assertEquals(6.0, sum.interpretRecursive(scope))
    }
}
