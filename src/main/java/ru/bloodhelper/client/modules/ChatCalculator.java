package ru.bloodhelper.client.modules;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;

/** Bounded decimal arithmetic; never evaluates Java, scripts, commands or network requests. */
public final class ChatCalculator {
    private static final MathContext PRECISION = new MathContext(24, RoundingMode.HALF_UP);
    public enum Error { NONE, EMPTY, SYNTAX, DIVISION_BY_ZERO, TOO_COMPLEX, TOO_LARGE }
    public record Result(String value, Error error) { public boolean valid() { return error == Error.NONE; } }
    private ChatCalculator() {}
    public static boolean isExpression(String message) { return message != null && message.stripLeading().startsWith("="); }

    public static Result calculate(String message) {
        if (!isExpression(message)) return new Result("", Error.SYNTAX);
        String expression = message.stripLeading().substring(1).trim().replace('−', '-');
        if (expression.isEmpty()) return new Result("", Error.EMPTY);
        if (expression.length() > 512) return new Result("", Error.TOO_COMPLEX);
        try {
            Parser parser = new Parser(expression);
            BigDecimal value = parser.expression(0).stripTrailingZeros();
            parser.whitespace();
            if (parser.at != expression.length()) throw new Invalid(Error.SYNTAX);
            if (Math.abs(value.scale()) > 180 || value.precision() > 180) throw new Invalid(Error.TOO_LARGE);
            String text = value.signum() == 0 ? "0" : value.toPlainString();
            if (text.length() > 200) throw new Invalid(Error.TOO_LARGE);
            return new Result(text, Error.NONE);
        } catch (Invalid error) { return new Result("", error.error); }
        catch (ArithmeticException | NumberFormatException error) { return new Result("", Error.TOO_LARGE); }
    }

    private static final class Invalid extends RuntimeException {
        final Error error;
        Invalid(Error error) { super(null, null, false, false); this.error = error; }
    }
    private static final class Parser {
        final String text;
        int at, operations;
        Parser(String text) { this.text = text; }
        void whitespace() { while (at < text.length() && Character.isWhitespace(text.charAt(at))) at++; }
        boolean take(char value) { whitespace(); if (at < text.length() && text.charAt(at) == value) { at++; return true; } return false; }
        void budget(int depth) { if (depth > 32 || ++operations > 256) throw new Invalid(Error.TOO_COMPLEX); }
        BigDecimal bound(BigDecimal value) {
            if (Math.abs(value.scale()) > 512 || value.precision() > 512) throw new Invalid(Error.TOO_LARGE);
            return value;
        }
        BigDecimal expression(int depth) {
            budget(depth);
            BigDecimal value = product(depth);
            while (true) {
                if (take('+')) { budget(depth); value = bound(value.add(product(depth), PRECISION)); }
                else if (take('-')) { budget(depth); value = bound(value.subtract(product(depth), PRECISION)); }
                else return value;
            }
        }
        BigDecimal product(int depth) {
            BigDecimal value = unary(depth);
            while (true) {
                if (take('*') || take('×')) { budget(depth); value = bound(value.multiply(unary(depth), PRECISION)); }
                else if (take('/') || take('÷')) {
                    budget(depth); BigDecimal other = unary(depth);
                    if (other.signum() == 0) throw new Invalid(Error.DIVISION_BY_ZERO);
                    value = bound(value.divide(other, PRECISION));
                } else if (take('%')) {
                    budget(depth); BigDecimal other = unary(depth);
                    if (other.signum() == 0) throw new Invalid(Error.DIVISION_BY_ZERO);
                    value = bound(value.remainder(other, PRECISION));
                } else return value;
            }
        }
        BigDecimal unary(int depth) {
            budget(depth);
            if (take('+')) return unary(depth + 1);
            if (take('-')) return unary(depth + 1).negate(PRECISION);
            BigDecimal value = atom(depth);
            if (take('^')) {
                BigDecimal exponent = unary(depth + 1);
                int power;
                try { power = exponent.intValueExact(); }
                catch (ArithmeticException error) { throw new Invalid(Error.SYNTAX); }
                if (Math.abs((long)power) > 100) throw new Invalid(Error.TOO_COMPLEX);
                if (power < 0 && value.signum() == 0) throw new Invalid(Error.DIVISION_BY_ZERO);
                return bound(value.pow(power, PRECISION));
            }
            return value;
        }
        BigDecimal atom(int depth) {
            budget(depth);
            if (take('(')) {
                BigDecimal value = expression(depth + 1);
                if (!take(')')) throw new Invalid(Error.SYNTAX);
                return value;
            }
            whitespace(); int start = at, digits = 0; boolean decimal = false;
            while (at < text.length()) {
                char c = text.charAt(at);
                if (c >= '0' && c <= '9') { digits++; at++; }
                else if ((c == '.' || c == ',') && !decimal) { decimal = true; at++; }
                else break;
            }
            if (digits == 0) throw new Invalid(Error.SYNTAX);
            if (digits > 64) throw new Invalid(Error.TOO_LARGE);
            return new BigDecimal(text.substring(start, at).replace(',', '.'), PRECISION);
        }
    }
}
