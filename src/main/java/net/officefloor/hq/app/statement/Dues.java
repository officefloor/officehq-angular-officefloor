package net.officefloor.hq.app.statement;

import java.util.List;
import net.officefloor.hq.app.claim.Claim;
import net.officefloor.hq.app.rate.Rate;

/** A claim's due figure, worked out as the screen shows it. */
final class Dues {

    private Dues() {
    }

    /** True when the claim's figure is fixed rather than live: a settled figure or a bound one. */
    static boolean fixed(Claim c) {
        return ("SETTLED".equals(c.status()) && c.due() != null) || (c.stated() && c.statedDue() != null);
    }

    /** The claim's due in cents: a settled claim's frozen figure, else the figure a statement bound it
     *  to, else its amount times its grade's rate in force on its date, rounded half to even; null
     *  when no figure applies. A live figure is at least the sheet's floor (in cents). */
    static Long figure(Claim c, String grade, List<Rate> rates, long floor) {
        if ("SETTLED".equals(c.status()) && c.due() != null) return cents(c.due());
        if (c.stated()) return c.statedDue() == null ? null : cents(c.statedDue());
        Long bp = rateOn(rates, grade, c.date());
        if (bp == null) return null;
        long n = cents(c.amount()) * bp;
        long q = n / 10000;
        long r = n % 10000;
        long due = r > 5000 || (r == 5000 && q % 2 == 1) ? q + 1 : q;
        return Math.max(due, floor);
    }

    /** The grade's rate on a date in hundredths of a percent: the latest from-date on or before it. */
    static Long rateOn(List<Rate> rates, String grade, String date) {
        Rate best = null;
        for (Rate r : rates) {
            if (!r.grade().equals(grade) || (r.from() != null && r.from().compareTo(date) > 0)) continue;
            if (best == null || (best.from() == null ? "" : best.from()).compareTo(r.from() == null ? "" : r.from()) < 0)
                best = r;
        }
        return best == null ? null : cents(best.rate());
    }

    /** "12.34" as 1234. */
    static long cents(String two) {
        String[] parts = two.split("\\.");
        String frac = ((parts.length > 1 ? parts[1] : "") + "00").substring(0, 2);
        return Long.parseLong(parts[0]) * 100 + Long.parseLong(frac);
    }
}
