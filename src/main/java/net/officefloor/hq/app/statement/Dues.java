package net.officefloor.hq.app.statement;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import net.officefloor.hq.app.claim.Claim;
import net.officefloor.hq.app.rate.RateChain;
import net.officefloor.hq.app.settings.DatedSettings;

/** A claim's due figure, worked out as the screen shows it. */
final class Dues {

    private Dues() {
    }

    /** True when the claim's figure is fixed rather than live: a settled figure or a bound one. */
    static boolean fixed(Claim c) {
        return settled(c) || (bound(c) && c.statedDue() != null);
    }

    /** True when the claim is bound by its statement: stated (a PENDING claim is bound like any other that counts). */
    static boolean bound(Claim c) {
        return c.stated();
    }

    /** True when the claim is bound to its whole due as shown (late charge and floor included): it
     *  shows and totals that figure as it is, its late charge no longer following the sheet's today. */
    static boolean boundWhole(Claim c) {
        return !settled(c) && bound(c) && c.statedWhole() && c.statedDue() != null;
    }

    /** The claim's figure in cents before its late charge and floor: a settled claim's frozen figure,
     *  else the figure a statement bound it to (its whole due when bound whole, see {@link #boundWhole}), else its amount times its grade's rate in force on
     *  its date (leaving out a forward-only rate saved after the claim was added), rounded as the policy date says (see {@link #round}); null when no figure applies. */
    static Long figure(Claim c, String grade, RateChain rates, DatedSettings dated, LocalDate policy) {
        if (settled(c)) return cents(c.due());
        if (bound(c)) return c.statedDue() == null ? null : cents(c.statedDue());
        Long bp = rates.bpFor(grade, c.date(), c.added());
        if (bp == null) return null;
        return round(c, dated, policy, cents(c.amount()) * bp);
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
     *  here is the one the late rules go by (see {@link #lateFrom}). A waived claim bears none. */
    static long late(Claim c, String grade, Long figure, LocalDate today, DatedSettings dated, LocalDate policy) {
        if (correction(c) || boundWhole(c)) return 0;
        if (figure == null || today == null || !("OPEN".equals(c.status()) || "PENDING".equals(c.status()))) return 0;
        if (c.deferredOn(today) || c.waived()) return 0;
        LocalDate dueBy = lateFrom(c, grade, dated);
        if (!dueBy.isBefore(today)) return 0;
        long periods = ChronoUnit.DAYS.between(dueBy, today) / 30;
        long sum = 0;
        for (long k = 1; k <= periods; k++) {
            long bp = dated.latePctOn(dueBy.plusDays(30 * k).toString());
            if (bp != 0) sum += round(c, dated, policy, (figure + sum) * bp);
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

    /** The claim's due in cents: a settled claim's frozen figure; a claim bound whole, the figure it is
     *  bound to; a correction's figure (no floor, no
     *  charge); otherwise its floored figure (the greater of the floor in force on its date and its
     *  figure) plus the late charge on {@code today} worked out on that floored figure; null when no figure applies. */
    static Long total(Claim c, String grade, RateChain rates, DatedSettings dated, LocalDate today,
            LocalDate policy) {
        Long f = figure(c, grade, rates, dated, policy);
        if (f == null) return null;
        if (settled(c) || correction(c) || boundWhole(c)) return f;
        long floored = Math.max(dated.floorOn(c.date()), f);
        return floored + late(c, grade, floored, today, dated, policy);
    }

    /** A holder's part of a shared claim in cents: a settled claim keeps its parts as frozen (its frozen figure
     *  times the share divided by 100, rounded half to even); otherwise the claim's amount times the share
     *  divided by 100, times the rate of the holder's grade ({@code holderGrade}, their grade on the claim's
     *  date) in force on the claim's date divided by 100, rounded like the claim; null (a part of 0.00 that
     *  gives the holder no figure) when that grade has no rate. */
    static Long sharePart(Claim c, net.officefloor.hq.app.claim.ClaimShare s, String holderGrade, RateChain rates,
            DatedSettings dated, LocalDate policy) {
        if (settled(c)) return s.partOf(cents(c.due()));
        Long bp = rates.bpFor(holderGrade, c.date(), c.added());
        if (bp == null) return null;
        java.math.BigInteger n = java.math.BigInteger.valueOf(cents(c.amount()))
                .multiply(java.math.BigInteger.valueOf(s.bp())).multiply(java.math.BigInteger.valueOf(bp));
        java.math.BigDecimal v = new java.math.BigDecimal(n).movePointLeft(8);
        String mode = dated == null ? null : dated.roundingOn(c.roundOn());
        boolean up = DatedSettings.HALF_UP.equals(mode)
                || (!DatedSettings.HALF_EVEN.equals(mode) && roundsHalfUp(c, policy));
        return v.setScale(0, up ? java.math.RoundingMode.HALF_UP : java.math.RoundingMode.HALF_EVEN).longValueExact();
    }

    /** True when the claim is a correction: its amount is negative. A correction carries no late charge. */
    static boolean correction(Claim c) {
        return c.amount().startsWith("-");
    }

    /** n / 10000 rounded for the claim: by the rounding mode in force on the date it rounds by (its
     *  own, or for a correction the corrected claim's) when one is; else half up when that date is
     *  before the policy date in force, else half to even. */
    static long round(Claim c, DatedSettings dated, LocalDate policy, long n) {
        String mode = dated == null ? null : dated.roundingOn(c.roundOn());
        if (DatedSettings.HALF_UP.equals(mode)) return halfUp(n);
        if (DatedSettings.HALF_EVEN.equals(mode)) return halfEven(n);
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

    /** The grade's rate on a date in hundredths of a percent: the sheet's own in force then, else its
     *  nearest ancestor's (see {@link RateChain}); null when none has one. */
    static Long rateOn(RateChain rates, String grade, String date) {
        return rates.bpOn(grade, date);
    }

    /** "12.34" as 1234; "-12.34" as -1234. */
    static long cents(String two) {
        if (two.startsWith("-")) return -cents(two.substring(1));
        String[] parts = two.split("\\.");
        String frac = ((parts.length > 1 ? parts[1] : "") + "00").substring(0, 2);
        return Long.parseLong(parts[0]) * 100 + Long.parseLong(frac);
    }
}
