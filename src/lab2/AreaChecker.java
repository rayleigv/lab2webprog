package lab2;

import java.math.BigDecimal;

/**
 * Area for variant 8177990:
 *   Quadrant I   (x >= 0, y >= 0): quarter circle of radius R      ->  x^2 + y^2 <= R^2
 *   Quadrant II  (x <  0, y >  0): empty
 *   Quadrant III (x <= 0, y <= 0): rectangle [-R/2; 0] x [-R; 0]   ->  x >= -R/2 and y >= -R
 *   Quadrant IV  (x >= 0, y <= 0): triangle with legs R/2           ->  y >= x - R/2
 * Exact BigDecimal arithmetic is used, so there are no rounding errors.
 */
public class AreaChecker {

    private static final BigDecimal TWO = new BigDecimal("2");

    public static boolean isHit(BigDecimal x, BigDecimal y, BigDecimal r) {
        int xSign = x.signum();   // -1, 0 or 1
        int ySign = y.signum();
        BigDecimal halfR = r.divide(TWO);

        // Quadrant I: quarter circle
        if (xSign >= 0 && ySign >= 0) {
            BigDecimal distanceSquared = x.multiply(x).add(y.multiply(y));
            if (distanceSquared.compareTo(r.multiply(r)) <= 0) return true;
        }

        // Quadrant III: rectangle
        if (xSign <= 0 && ySign <= 0) {
            if (x.compareTo(halfR.negate()) >= 0 && y.compareTo(r.negate()) >= 0) return true;
        }

        // Quadrant IV: triangle under the line y = x - R/2
        if (xSign >= 0 && ySign <= 0) {
            if (y.compareTo(x.subtract(halfR)) >= 0) return true;
        }

        return false;
    }
}
