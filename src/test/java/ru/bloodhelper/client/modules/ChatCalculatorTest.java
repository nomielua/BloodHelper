package ru.bloodhelper.client.modules;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ChatCalculatorTest {
    private static void value(String expression, String expected) {
        var result = ChatCalculator.calculate(expression);
        assertEquals(ChatCalculator.Error.NONE, result.error(), expression);
        assertEquals(expected, result.value());
    }
    @Test void stackPricesAndTradeRemainders() {
        value("= 64 * 230", "14720"); value("= (64 * 230 + 30) / 2", "7375"); value("= 130 % 64", "2");
    }
    @Test void decimalArithmeticAvoidsBinaryRoundingNoise() {
        value("= 0.1 + 0.2", "0.3"); value("= 1,5 × 4", "6"); value("= 3 ÷ 2", "1.5"); value("= .5 + 2.", "2.5");
    }
    @Test void precedenceAndRightAssociativePowers() {
        value("= -2^2", "-4"); value("= (-2)^2", "4"); value("= 2^3^2", "512"); value("= 2^-3", "0.125");
        value("= 2 + 3 * 4", "14"); value("= 4 -- 2", "6"); value("= -0.0", "0"); value("= 5 − 2", "3"); value("= −2^2", "-4");
    }
    @Test void zeroDivisionAndIncompleteExpressionsReturnErrors() {
        for (String text : new String[]{"=1/0", "=5%0", "=0^-1"})
            assertEquals(ChatCalculator.Error.DIVISION_BY_ZERO, ChatCalculator.calculate(text).error());
        for (String text : new String[]{"=", "= ", "=2+", "=(2", "=2)", "=1..5", "=2^0.5", "=2 3", "=2(3)"})
            assertFalse(ChatCalculator.calculate(text).valid(), text);
    }
    @Test void textCommandsAndScriptSyntaxAreNeverEvaluated() {
        for (String text : new String[]{"/msg user 2+3", "hello", "=System.exit(0)", "=fetch('x')", "=1; 2", "=NaN", "=Infinity"})
            assertFalse(ChatCalculator.calculate(text).valid(), text);
        assertFalse(ChatCalculator.isExpression("/msg player = 2 + 2"));
        assertTrue(ChatCalculator.isExpression("  = 2 + 2"));
    }
    @Test void maliciousDepthAndMagnitudeAreBounded() {
        for (String text : new String[]{"=" + "(".repeat(100) + "1" + ")".repeat(100), "=" + "-".repeat(100) + "1",
                "=9^9^9", "=2^2147483648", "=" + "9".repeat(65), "=" + "1+".repeat(300) + "1", "=(10^100)^100"})
            assertFalse(ChatCalculator.calculate(text).valid(), text);
    }
    @Test void repeatingFractionsAreReadableAndBounded() {
        value("= 1 / 3", "0.333333333333333333333333");
        value("= 100 / 4", "25");
    }
}
