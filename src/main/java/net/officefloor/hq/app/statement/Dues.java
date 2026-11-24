package net.officefloor.hq.app.statement;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import net.officefloor.hq.app.claim.Claim;
import net.officefloor.hq.app.rate.Rate;
import net.officefloor.hq.app.settings.DatedSettings;

/** A claim's due figure, worked out as the screen shows it. */
final class Dues {

    private Dues() {
    }

    /** True when the claim's figure is fixed rather than live: a settled figure or a bound one. */
    static boolean fixed(Claim c) {
        return settled(c) || (bound(c) && c.statedDue() != null);
    }

    /** True when the claim is bound by its statement: stated, and not PENDING (a pending claim shows its live figure). */
    static boolean bound(Claim c) {
        return c.stated() && !"PENDING".equals(c.status());
    }

    /** The claim's figure in cents before its late charge and floor: a settled claim's frozen figure,
     *  else the rate figure a statement bound it to, else its amount times its grade's rate in force on
     *  its date, rounded as the policy date says (see {@link #round}); null when no figure applies. */
    static Long figure(Claim c, String grade, List<Rate> rates, DatedSettings dated, LocalDate policy) {
        if (settled(c)) return cents(c.due());
        if (bound(c)) return c.statedDue() == null ? null : cents(c.statedDue());
        Long bp = rateOn(rates, grade, c.date());
        if (bp == null) return null;
        return round(c, policy, cents(c.amount()) * bp);
    }

    /** True when the claim is settled with a frozen figure, or was and has since been voided (it keeps
     *  the frozen figure it shows; a void claim counts in no total). */
    static boolean settled(Claim c) {
        return ("SETTLED".equals(c.status()) || "VOID".equals(c.status())) && c.due() != null;
    }

    /** The late charge in cents on a claim whose figure is {@code figure}: when it is OPEN or PENDING and past its
     *  due-by (fixed when it was created) on {@code today}, for each full 30 days it is overdue, the late
     *  percent in force on that boundary date (the due-by plus 30, 60, 90 ... days; hundredths of a
     *  percent) of the figure plus the charges of the boundaries before it (compounding), each rounded
     *  as the policy date says, the charges added up; else 0. The due-by
     *  here is the one the late rules go by (see {@link #lateFrom}). */
    static long late(Claim c, String grade, Long figure, LocalDate today, DatedSettings dated, LocalDate policy) {
        if (correction(c)) return 0;
        if (figure == null || today == null || !("OPEN".equals(c.status()) || "PENDING".equals(c.status()))) return 0;
        if (c.deferredOn(today)) return 0;
        LocalDate dueBy = lateFrom(c, grade, dated);
        if (!dueBy.isBefore(today)) return 0;
        long periods = ChronoUnit.DAYS.between(dueBy, today) / 30;
        long sum = 0;
        for (long k = 1; k <= periods; k++) {
            long bp = dated.latePctOn(dueBy.plusDays(30 * k).toString());
            if (bp != 0) sum += round(c, policy, (figure + sum) * bp);
        }
        return sum;
    }

    /** The date the overdue and late rules count from: the claim's due-by plus the grace days of the
     *  grade (its person's grade in force on the claim's date) in force on the claim's date; the
     *  due-by itself when that grade has no grace then. */
    static LocalDate lateFrom(Claim c, String grade, DatedSettings dated) {
        LocalDate dueBy = LocalDate.parse(c.dueBy());
        Integer grace = dated == null ? null : dated.gradeGraceOn(grade, c.date());
        return grace == null ? dueBy : dueBy.plusDays(grace);
    }

    /** The claim's due in cents: a settled claim's frozen figure; a correction's figure (no floor, no
     *  charge); otherwise the greater of the floor in force on its date and its figure plus its late
     *  charge on {@code today}; null when no figure applies. */
    static Long total(Claim c, String grade, List<Rate> rates, DatedSettings dated, LocalDate today,
            LocalDate policy) {
        Long f = figure(c, grade, rates, dated, policy);
        if (f == null) return null;
        if (settled(c) || correction(c)) return f;
        return Math.max(dated.floorOn(c.date()), f + late(c, grade, f, today, dated, policy));
    }

    /** True when the claim is a correction: its amount is negative. A correction carries no late charge. */
    static boolean correction(Claim c) {
        return c.amount().startsWith("-");
    }

    /** n / 10000 rounded for the claim: half up when the date it rounds by (its own, or for a
     *  correction the corrected claim's) is before the policy date in force, else half to even. */
    static long round(Claim c, LocalDate policy, long n) {
        return roundsHalfUp(c, policy) ? halfUp(n) : halfEven(n);
    }

    /** True when the claim rounds half up: the date it rounds by is before the policy date. */
    static boolean roundsHalfUp(Claim c, LocalDate policy) {
        return policy != null && LocalDate.parse(c.roundOn()).isBefore(policy);
    }

    /** n / 10000, rounded half up (a negative n rounds its size the same way and keeps its sign). */
    static long halfUp(long n) {
        if (n < 0) return -halfUp(-n);
        return (n + 5000) / 10000;
    }

    /** n / 10000, rounded half to even (a negative n rounds its size the same way and keeps its sign). */
    static long halfEven(long n) {
        if (n < 0) return -halfEven(-n);
        long q = n / 10000;
        long r = n % 10000;
        return r > 5000 || (r == 5000 && q % 2 == 1) ? q + 1 : q;
    }

    /** The grade's rate on a date in hundredths of a percent: the latest from-date on or before it;
     *  null when there is none, or when the date is after that rate's to-date. */
    static Long rateOn(List<Rate> rates, String grade, String date) {
        Rate best = null;
        for (Rate r : rates) {
            if (!r.grade().equals(grade) || (r.from() != null && r.from().compareTo(date) > 0)) continue;
            if (best == null || (best.from() == null ? "" : best.from()).compareTo(r.from() == null ? "" : r.from()) < 0)
                best = r;
        }
        if (best == null || (best.to() != null && best.to().compareTo(date) < 0)) return null;
        return cents(best.rate());
    }

    /** "12.34" as 1234; "-12.34" as -1234. */
    static long cents(String two) {
        if (two.startsWith("-")) return -cents(two.substring(1));
        String[] parts = two.split("\\.");
        String frac = ((parts.length > 1 ? parts[1] : "") + "00").substring(0, 2);
        return Long.parseLong(parts[0]) * 100 + Long.parseLong(frac);
    }
}
