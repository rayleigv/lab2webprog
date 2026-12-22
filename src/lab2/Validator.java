package lab2;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Server-side validation of X, Y, R.
 * BigDecimal is used instead of double so that values like
 * "4.99999999999999999" are not rounded to 5.
 */
public class Validator {

    private static final BigDecimal[] ALLOWED_X = {
            new BigDecimal("-2"), new BigDecimal("-1.5"), new BigDecimal("-1"),
            new BigDecimal("-0.5"), new BigDecimal("0"), new BigDecimal("0.5"),
            new BigDecimal("1"), new BigDecimal("1.5"), new BigDecimal("2")
    };
    private static final BigDecimal Y_MIN = new BigDecimal("-5");
    private static final BigDecimal Y_MAX = new BigDecimal("5");
    private static final BigDecimal R_MIN = new BigDecimal("2");
    private static final BigDecimal R_MAX = new BigDecimal("5");
    private static final boolean INCLUSIVE = true;   // must match script.js

    private static final Pattern NUMBER = Pattern.compile("^[-+]?\\d+(\\.\\d+)?$");

    /** Validation result: either three numbers or an error message. */
    public static class Result {
        private final BigDecimal x, y, r;
        private final String error;

        Result(BigDecimal x, BigDecimal y, BigDecimal r, String error) {
            this.x = x;
            this.y = y;
            this.r = r;
            this.error = error;
        }

        static Result fail(String message) {
            return new Result(null, null, null, message);
        }

        public boolean isValid() { return error == null; }
        public BigDecimal x()    { return x; }
        public BigDecimal y()    { return y; }
        public BigDecimal r()    { return r; }
        public String error()    { return error; }
    }

    public static Result validate(Map<String, List<String>> params) {
        // --- X ---
        String xRaw = single(params, "x");
        if (xRaw == null) return Result.fail("Нужно передать ровно одно значение X.");
        BigDecimal x = parse(xRaw);
        if (x == null) return Result.fail("X должно быть числом.");
        if (!isAllowedX(x)) return Result.fail("X должно быть одним из: -2, -1.5, -1, -0.5, 0, 0.5, 1, 1.5, 2.");

        // --- Y ---
        String yRaw = single(params, "y");
        if (yRaw == null) return Result.fail("Нужно передать ровно одно значение Y.");
        BigDecimal y = parse(yRaw);
        if (y == null) return Result.fail("Y должно быть числом.");
        if (!inRange(y, Y_MIN, Y_MAX)) return Result.fail("Y должно быть в диапазоне " + range(Y_MIN, Y_MAX) + ".");

        // --- R ---
        String rRaw = single(params, "r");
        if (rRaw == null) return Result.fail("Нужно передать ровно одно значение R.");
        BigDecimal r = parse(rRaw);
        if (r == null) return Result.fail("R должно быть числом.");
        if (!inRange(r, R_MIN, R_MAX)) return Result.fail("R должно быть в диапазоне " + range(R_MIN, R_MAX) + ".");

        return new Result(x, y, r, null);
    }

    /** Returns the parameter value if it was sent exactly once, otherwise null. */
    private static String single(Map<String, List<String>> params, String name) {
        List<String> values = params.get(name);
        if (values == null || values.size() != 1) return null;
        return values.get(0).trim().replace(',', '.');
    }

    private static BigDecimal parse(String s) {
        if (!NUMBER.matcher(s).matches()) return null;
        return new BigDecimal(s);
    }

    private static boolean isAllowedX(BigDecimal x) {
        for (BigDecimal allowed : ALLOWED_X) {
            if (allowed.compareTo(x) == 0) return true;   // compareTo: 1.0 equals 1
        }
        return false;
    }

    private static boolean inRange(BigDecimal v, BigDecimal min, BigDecimal max) {
        int lower = v.compareTo(min);
        int upper = v.compareTo(max);
        return INCLUSIVE ? (lower >= 0 && upper <= 0) : (lower > 0 && upper < 0);
    }

    private static String range(BigDecimal min, BigDecimal max) {
        return INCLUSIVE ? "[" + min + "; " + max + "]" : "(" + min + "; " + max + ")";
    }
}
