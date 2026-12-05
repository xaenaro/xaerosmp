package dev.irwan.donuteco;

import java.math.BigDecimal;
import java.math.RoundingMode;

public final class Money {
    private static final String[] SUF = {"", "K", "M", "B", "T"};

    private Money() {}

    /** 1500 -> $1.5K, 2000000 -> $2M */
    public static String format(double v) {
        int i = 0;
        double x = v;
        while (Math.abs(x) >= 1000 && i < SUF.length - 1) {
            x /= 1000;
            i++;
        }
        String s = BigDecimal.valueOf(x).setScale(2, RoundingMode.DOWN).stripTrailingZeros().toPlainString();
        return "$" + s + SUF[i];
    }

    /** Terima "500", "1k", "2.5m", "1b", "$1,000". Lempar NumberFormatException kalau invalid. */
    public static double parse(String in) {
        if (in == null) throw new NumberFormatException();
        String s = in.trim().toLowerCase().replace(",", "").replace("$", "");
        if (s.isEmpty()) throw new NumberFormatException();
        double mult = 1;
        char last = s.charAt(s.length() - 1);
        switch (last) {
            case 'k' -> mult = 1_000d;
            case 'm' -> mult = 1_000_000d;
            case 'b' -> mult = 1_000_000_000d;
            case 't' -> mult = 1_000_000_000_000d;
            default -> {}
        }
        if (mult != 1) s = s.substring(0, s.length() - 1);
        double v = Double.parseDouble(s) * mult;
        if (Double.isNaN(v) || Double.isInfinite(v) || v <= 0) throw new NumberFormatException();
        return v;
    }
}
