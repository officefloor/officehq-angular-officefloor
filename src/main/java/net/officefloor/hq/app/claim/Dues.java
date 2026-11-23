package net.officefloor.hq.app.claim;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;
import net.officefloor.hq.app.rate.Rate;

/** What is due on claims — the same rules the screen shows. */
public final class Dues {
    private Dues() {
    }

    /** Only OPEN, PENDING and SETTLED claims count toward claimed and due totals. */
    public static boolean counts(Claim c) {
        return c.status().isOpen() || c.status() == ClaimStatus.SETTLED;
    }

    /**
     * Whether the claim counts in live totals: it counts, is not deferred now, and is not an open (OPEN or PENDING) claim,
     * unbound by a statement, its person has left out ({@code heldOn}: retired). A hold no longer leaves a claim out of
     * any total; it only takes the person's cut out of the pools.
     */
    public static boolean countsLive(Claim c, Predicate<LocalDate> heldOn) {
        return counts(c) && !c.deferred() && !(c.status().isOpen() && !bound(c) && heldOn.test(c.date()));
    }

    /**
     * Whether the claim counts toward claimed: it counts, is not deferred now, and is not an open (OPEN or PENDING) claim,
     * unbound by a statement, its person has left out ({@code retiredOn}). A hold (the person's or the claim's) does not
     * take it out of claimed: only its due leaves the totals while held.
     */
    public static boolean countsClaimed(Claim c, Predicate<LocalDate> retiredOn) {
        return counts(c) && !c.deferred() && !(c.status().isOpen() && !bound(c) && retiredOn.test(c.date()));
    }

    private static final java.util.regex.Pattern LOG_LINE = java.util.regex.Pattern
            .compile("^(\\S+) by .* on (\\d{4}-\\d{2}-\\d{2}) due=.*$");

    /** The status the claim had at the end of {@code end}, as its status log records it; null when added after it. */
    public static ClaimStatus statusAsOf(Claim c, LocalDate end) {
        ClaimStatus status = null;
        for (String line : c.log() == null ? List.<String>of() : c.log()) {
            var m = LOG_LINE.matcher(line);
            if (m.matches() && !LocalDate.parse(m.group(2)).isAfter(end)) {
                status = ClaimStatus.valueOf(m.group(1));
            }
        }
        return status;
    }

    /**
     * Whether the claim counts in a period ending {@code end}: by the status it had then (OPEN, PENDING or SETTLED), not deferred now,
     * and not (open now, unbound) left out by its person ({@code heldOn}: retired); a hold does not leave it out.
     */
    public static boolean countsAsOf(Claim c, LocalDate end, Predicate<LocalDate> heldOn) {
        if (voidedSettled(c)) {
            return false;
        }
        ClaimStatus status = statusAsOf(c, end);
        if (status == null || !(status.isOpen() || status == ClaimStatus.SETTLED) || c.deferred()) {
            return false;
        }
        return !(c.status().isOpen() && !bound(c) && heldOn.test(c.date()));
    }

    /** Whether the claim keeps the figure fixed when it was settled: SETTLED, or a settled claim since voided. */
    static boolean frozen(Claim c) {
        return c.status() == ClaimStatus.SETTLED || voidedSettled(c);
    }

    /** Whether the claim keeps its shares' parts as frozen: it keeps the due fixed when it was settled. */
    public static boolean partsFrozen(Claim c) {
        return frozen(c) && c.settledDue() != null;
    }

    /** A SETTLED claim since voided: its frozen figure leaves every total, of every period too. */
    public static boolean voidedSettled(Claim c) {
        return c.status() == ClaimStatus.VOID && c.settledDue() != null;
    }

    /** The sheet's today on which the claim was last settled, as its status log records it; null when never. */
    public static LocalDate settledOn(Claim c) {
        return lastOn(c, ClaimStatus.SETTLED);
    }

    /** The sheet-today of the claim's last status log line with the given status; null when it has none. */
    public static LocalDate lastOn(Claim c, ClaimStatus status) {
        LocalDate on = null;
        for (String line : c.log() == null ? List.<String>of() : c.log()) {
            var m = LOG_LINE.matcher(line);
            if (m.matches() && m.group(1).equals(status.name())) {
                on = LocalDate.parse(m.group(2));
            }
        }
        return on;
    }

    /** Whether a statement binds the claim's figure now: it was bound (a PENDING claim too, like any claim that counts). */
    public static boolean bound(Claim c) {
        return c.stated();
    }

    /** Whether the claim is a correction (a negative amount naming the settled claim it corrects): no floor, no late charge. */
    public static boolean isCorrection(Claim c) {
        return c.corrects() != null;
    }

    /** Whether the claim keeps a figure that does not follow the rates: fixed at settling, or bound by a statement. */
    public static boolean hasFixedFigure(Claim c) {
        return (frozen(c) && c.settledDue() != null) || (bound(c) && c.statedDue() != null);
    }

    /**
     * The claim's due figure (null: n/a): the figure fixed when it was settled, else the figure its
     * person's last statement bound it to, else the amount at {@code rateOnDate} (the rate of its
     * person's grade in force on the claim's date; null when none), rounded as {@link #rounding} says.
     * The floor is not applied here: it is applied to this figure before the late charge (see {@link #due}).
     */
    public static BigDecimal figure(Claim c, Rate rateOnDate, Late late) {
        if (frozen(c) && c.settledDue() != null) {
            return c.settledDue();
        }
        if (bound(c)) {
            return c.statedDue();
        }
        if (rateOnDate == null) {
            return null;
        }
        return c.amount().multiply(rateOnDate.pct()).movePointLeft(2).setScale(2, rounding(c, late));
    }

    /**
     * What makes the late charge: the sheet's today and the late percent by date (each 30-day boundary of an
     * overdue claim is charged the one in force on it); with the policy date that decides how a claim's figures round.
     */
    public record Late(LocalDate today, Function<LocalDate, BigDecimal> pctOn, LocalDate policy,
            java.util.function.ToIntFunction<Claim> graceOf, Function<LocalDate, RoundingMode> modeOn) {
        /** Without a rounding mode by date (the policy date decides). */
        public Late(LocalDate today, Function<LocalDate, BigDecimal> pctOn, LocalDate policy,
                java.util.function.ToIntFunction<Claim> graceOf) {
            this(today, pctOn, policy, graceOf, null);
        }

        /** No late charge at all (and every figure rounds half to even). */
        public static final Late NONE = new Late(null, date -> BigDecimal.ZERO, null);

        /** Without grace days. */
        public Late(LocalDate today, Function<LocalDate, BigDecimal> pctOn, LocalDate policy) {
            this(today, pctOn, policy, c -> 0);
        }

        /** The claim's grace days: those of its person's grade in force on its date, in force on that date (0: none). */
        public int grace(Claim c) {
            return graceOf == null ? 0 : graceOf.applyAsInt(c);
        }

        /** The late percent in force on a date. */
        public BigDecimal pct(LocalDate date) {
            return pctOn == null ? null : pctOn.apply(date);
        }
    }

    /** Whether the claim is overdue: open (OPEN or PENDING) and its due-by (fixed when it was created) plus its grace days is before today. */
    public static boolean overdue(Claim c, Late late) {
        return c.status().isOpen() && !c.deferred() && late.today() != null && c.dueBy() != null
                && graceDueBy(c, late).isBefore(late.today());
    }

    /** The date the claim's overdue counting starts from: its due-by plus its grace days (the due-by itself is unchanged). */
    public static LocalDate graceDueBy(Claim c, Late late) {
        return c.dueBy() == null ? null : c.dueBy().plusDays(late.grace(c));
    }

    /**
     * The late charge on a figure, compounding: for each full 30 days the claim is overdue, the late percent
     * in force on that boundary date (its due-by plus 30, 60, 90 ... days) of the figure plus the charges of
     * the boundaries before it, each rounded as {@link #rounding} says, added up; zero when it is not
     * overdue (or the figure is n/a).
     */
    public static BigDecimal lateCharge(Claim c, BigDecimal figure, Late late) {
        BigDecimal total = BigDecimal.ZERO.setScale(2);
        if (figure == null || c.waived() || isCorrection(c) || !overdue(c, late) || late.pctOn() == null) {
            return total;
        }
        LocalDate start = graceDueBy(c, late);
        long periods = ChronoUnit.DAYS.between(start, late.today()) / 30;
        RoundingMode mode = rounding(c, late);
        for (long k = 1; k <= periods; k++) {
            BigDecimal pct = late.pct(start.plusDays(30 * k));
            if (pct == null || pct.signum() == 0) {
                continue;
            }
            total = total.add(figure.add(total).multiply(pct).movePointLeft(2).setScale(2, mode));
        }
        return total;
    }

    /**
     * How the claim's live figures round: by the sheet's rounding mode in force on the claim's date when one is;
     * else half up when the date deciding it (the date of the claim a
     * correction corrects, else its own) is before the sheet's policy date, else half to even.
     */
    public static RoundingMode rounding(Claim c, Late late) {
        RoundingMode set = late.modeOn() == null || c.date() == null ? null : late.modeOn().apply(c.date());
        if (set != null) {
            return set;
        }
        LocalDate date = c.roundDate() != null ? c.roundDate() : c.date();
        return late.policy() != null && date != null && date.isBefore(late.policy()) ? RoundingMode.HALF_UP
                : RoundingMode.HALF_EVEN;
    }

    /**
     * The claim's due (null: n/a): the figure fixed when it was settled (the late charge frozen in),
     * else the due its person's last statement bound it to (late charge and floor included, as shown then),
     * else its floored figure (the greater of the sheet's floor in force on the claim's date and its figure)
     * plus the late charge worked out on that floored figure as of the sheet's today. A correction has no floor and no late charge.
     */
    public static BigDecimal due(Claim c, Rate rateOnDate, Function<LocalDate, BigDecimal> floor, Late late) {
        if (frozen(c) && c.settledDue() != null) {
            return c.settledDue();
        }
        if (bound(c)) {
            return c.statedDue(); // bound as shown: late charge and floor included, not following the sheet's today
        }
        BigDecimal figure = figure(c, rateOnDate, late);
        if (figure == null) {
            return null;
        }
        if (!isCorrection(c)) {
            BigDecimal least = floor == null ? null : floor.apply(c.date());
            if (least != null && figure.compareTo(least) < 0) {
                figure = least.setScale(2);
            }
        }
        return figure.add(lateCharge(c, figure, late));
    }

    /**
     * The date of a person's latest claim that counts (as toward the due-total; null when none does): the date whose
     * cap holds their due-total.
     */
    public static LocalDate latestCounted(List<Claim> claims, Predicate<LocalDate> heldOn) {
        LocalDate latest = null;
        for (Claim c : claims) {
            if (c.date() != null && countsLive(c, heldOn) && (latest == null || c.date().isAfter(latest))) {
                latest = c.date();
            }
        }
        return latest;
    }

    /** A due-total held to the cap (null cap: none; a null total, n/a, is not capped). */
    public static BigDecimal capped(BigDecimal total, BigDecimal cap) {
        return total == null || cap == null || total.compareTo(cap) <= 0 ? total : cap.setScale(2);
    }

    /**
     * A due-total held to the cap less the person's cut total (not below 0.00): the cap covers the due-total plus the
     * cut total (null cap: none; a null total, n/a, is not capped).
     */
    public static BigDecimal capped(BigDecimal total, BigDecimal cap, BigDecimal cutTotal) {
        if (cap == null || cutTotal == null) {
            return capped(total, cap);
        }
        BigDecimal room = cap.subtract(cutTotal);
        return capped(total, room.signum() < 0 ? BigDecimal.ZERO : room);
    }

    /**
     * A person's due-total: the sum of the dues (figure plus late charge) of their claims that count (a claim without one
     * adds nothing). Null (n/a) when their grade has no rate in force on {@code today} and no counted
     * claim keeps a fixed figure.
     */
    public static BigDecimal total(List<Claim> claims, LocalDate today, Function<LocalDate, Rate> rateOn,
            Function<LocalDate, BigDecimal> floor, Late late) {
        return total(claims, date -> false, today, rateOn, floor, late);
    }

    /** As {@link #total(List, LocalDate, Function, BigDecimal, Late)}, leaving out the open claims dated within a hold ({@code heldOn}) and not bound by a statement. */
    public static BigDecimal total(List<Claim> claims, Predicate<LocalDate> heldOn, LocalDate today, Function<LocalDate, Rate> rateOn,
            Function<LocalDate, BigDecimal> floor, Late late) {
        return total(claims, heldOn, today, rateOn, floor, late, date -> false);
    }

    /**
     * As {@link #total(List, Predicate, LocalDate, Function, BigDecimal, Late)} for a person whose grade is dated:
     * {@code otherGrade} tells the claim dates on which they held a grade other than the one in force on
     * {@code today}. A counted claim priced at such a grade, with a figure, also keeps the total from n/a; so does
     * one dated on or before {@code today} with a figure (priced at a rate that has since ended at its to-date).
     */
    public static BigDecimal total(List<Claim> claims, Predicate<LocalDate> heldOn, LocalDate today, Function<LocalDate, Rate> rateOn,
            Function<LocalDate, BigDecimal> floor, Late late, Predicate<LocalDate> otherGrade) {
        return totalFor(claims, heldOn, today, (c, date) -> rateOn.apply(date), floor, late, otherGrade);
    }

    /**
     * As {@link #total(List, Predicate, LocalDate, Function, Function, Late, Predicate)} with the rate looked up for each
     * claim ({@code rateFor} of the claim and a date; a null claim asks for the rate in force), so a forward-only rate
     * prices only the claims added after it was saved.
     */
    public static BigDecimal totalFor(List<Claim> claims, Predicate<LocalDate> heldOn, LocalDate today,
            java.util.function.BiFunction<Claim, LocalDate, Rate> rateFor, Function<LocalDate, BigDecimal> floor, Late late,
            Predicate<LocalDate> otherGrade) {
        List<Claim> counted = claims.stream().filter(c -> countsLive(c, heldOn)).toList();
        if (rateFor.apply(null, today) == null && counted.stream().noneMatch(c -> hasFixedFigure(c)
                || ((otherGrade.test(c.date()) || (today != null && c.date() != null && !c.date().isAfter(today)))
                        && due(c, rateFor.apply(c, c.date()), floor, late) != null))) {
            return null;
        }
        BigDecimal total = BigDecimal.ZERO.setScale(2);
        for (Claim c : counted) {
            BigDecimal due = due(c, rateFor.apply(c, c.date()), floor, late);
            if (due != null) {
                total = total.add(due);
            }
        }
        return total;
    }
}
