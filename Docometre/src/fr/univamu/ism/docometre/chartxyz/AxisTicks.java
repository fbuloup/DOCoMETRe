package fr.univamu.ism.docometre.chartxyz;

import java.util.Locale;

/**
 * Axis ticks: "round" steps (1, 2 or 5 x 10^n), tick values within an
 * interval and label formatting.
 */
public final class AxisTicks {

    private AxisTicks() {
    }

    /** "Round" tick step (1, 2 or 5 x 10^n) closest to rawStep. */
    public static double niceStep(double rawStep) {
        if (!(rawStep > 0)) return 1;
        double magnitude = Math.pow(10, Math.floor(Math.log10(rawStep)));
        double normalized = rawStep / magnitude;
        double nice = (normalized < 1.5) ? 1 : (normalized < 3.5) ? 2 : (normalized < 7.5) ? 5 : 10;
        return nice * magnitude;
    }

    /** Tick values that are multiples of step within [min, max] (at most 100). */
    public static double[] ticks(double min, double max, double step) {
        long first = (long) Math.ceil(min / step);
        int n = (int) Math.max(0, Math.min(100, Math.floor(max / step) - first + 1));
        double[] values = new double[n];
        for (int i = 0; i < n; i++) values[i] = (first + i) * step;
        return values;
    }

    /** Formats a tick with just enough decimals for the step used, avoiding "-0". */
    public static String format(double value, double step) {
        if (Math.abs(value) < step * 1e-6) value = 0;
        if (step >= 1e6 || step < 1e-4) return String.format(Locale.US, "%.3g", value);
        return String.format(Locale.US, "%." + decimals(step) + "f", value);
    }

    /** True if the tick labels of step are written with a fixed number of decimals ({@link #decimals}), false in scientific notation. */
    public static boolean hasFixedDecimals(double step) {
        return step >= 1e-4 && step < 1e6;
    }

    /** Decimals of the tick labels of step (0 for a step of at least 1); meaningful if {@link #hasFixedDecimals}. */
    public static int decimals(double step) {
        return (int) Math.max(0, -Math.floor(Math.log10(step)));
    }

    /**
     * Value of a cursor on an axis whose ticks have the given step: one more
     * decimal than the tick labels, so that the cursor is always at least as
     * precise as the axis, whatever the zoom (100.013 between the ticks
     * 100.01 and 100.02, where 4 significant digits gave 100.0). For very
     * large or very small steps (ticks in scientific notation): 4 significant
     * digits ({@link CurrentValues#format}). Avoids the display of "-0.000".
     */
    public static String formatCursor(double value, double step) {
        if (!hasFixedDecimals(step)) return CurrentValues.format(value);
        if (Math.abs(value) < step * 1e-6) value = 0;
        return String.format(Locale.US, "%." + (decimals(step) + 1) + "f", value);
    }

    /** Formats a value with 2 decimals, avoiding the display of "-0.00" (ticks of the 3D boxes). */
    public static String format2(float value) {
        if (Math.abs(value) < 0.005f) value = 0f;
        return String.format(Locale.US, "%.2f", value);
    }
}
