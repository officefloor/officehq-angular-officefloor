package net.officefloor.hq.app.statement;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import net.officefloor.hq.app.claim.ClaimResponse;
import net.officefloor.hq.app.person.GradeFrom;
import net.officefloor.hq.app.rate.RateResponse;

/**
 * The figures the screen shows for a person's claims, worked the same way: a settled claim's fixed
 * due, else the figure its last statement bound it to, else its amount at the rate in force
 * on its date of the grade its person held on that date (rounded by its date against the policy date, two decimals), raised to the floor, with any late charge worked out on that floored figure; null (n/a) when there is none.
 */
public final class Dues {

    /**
     * What the late charge is worked from: the sheet's today (yyyy-mm-dd; null: no charge), its terms in
     * days and its late percent; and the policy date in force (its setting, else today) that decides how a
     * claim's live figures round, unless the rounding mode in force on a claim's date (roundings: half-up,
     * half-even, or null/blank for none) says how.
     */
    public record Late(String today, int terms, BigDecimal pct, String policy,
            java.util.function.Function<String, BigDecimal> pcts,
            java.util.function.BiFunction<String, String, Integer> graces,
            java.util.function.Function<String, String> roundings) {
        public Late(String today, int terms, BigDecimal pct, String policy,
                java.util.function.Function<String, BigDecimal> pcts,
                java.util.function.BiFunction<String, String, Integer> graces) {
            this(today, terms, pct, policy, pcts, graces, null);
        }

        public Late(String today, int terms, BigDecimal pct) {
            this(today, terms, pct, today, null, null);
        }

        public Late(String today, int terms, BigDecimal pct, String policy) {
            this(today, terms, pct, policy, null, null);
        }

        public Late(String today, int terms, BigDecimal pct, String policy,
                java.util.function.Function<String, BigDecimal> pcts) {
            this(today, terms, pct, policy, pcts, null);
        }

        /** The grace days (0: none) of a grade in force on a date (yyyy-mm-dd). */
        public int graceOn(String grade, String date) {
            if (graces == null || grade == null || date == null) {
                return 0;
            }
            Integer g = graces.apply(grade, date);
            return g == null ? 0 : g;
        }

        /** The late percent in force on a date (yyyy-mm-dd), such as a late-charge boundary. */
        public BigDecimal pctOn(String date) {
            return pcts == null || date == null ? pct : pcts.apply(date);
        }
    }

    /**
     * How a claim of the given rounding date (yyyy-mm-dd) rounds its live figures: half up when it is
     * dated before the sheet's policy date, half to even on or after it (or when there is no policy date); a rounding
     * mode in force on the date overrides the policy date.
     */
    public static RoundingMode rounding(String date, Late late) {
        if (late != null && late.roundings() != null && date != null) {
            RoundingMode mode = mode(late.roundings().apply(date));
            if (mode != null) {
                return mode;
            }
        }
        String policy = late == null ? null : late.policy();
        return policy != null && date != null && date.compareTo(policy) < 0 ? RoundingMode.HALF_UP
                : RoundingMode.HALF_EVEN;
    }

    /** The rounding mode a setting value names (half-up, half-even); null for none. */
    public static RoundingMode mode(String value) {
        if (value == null) {
            return null;
        }
        return switch (value) {
            case "half-up" -> RoundingMode.HALF_UP;
            case "half-even" -> RoundingMode.HALF_EVEN;
            default -> null;
        };
    }

    private final List<RateResponse> rates;
    /** The floor in force on a date (yyyy-mm-dd). */
    private final java.util.function.Function<String, BigDecimal> floor;
    private final Late late;
    /** The date of each opened claim on the sheet, by number: a correction rounds by its corrected claim's. */
    private final Map<String, String> numbered;

    public Dues(List<RateResponse> rates, BigDecimal floor, Late late, Map<String, String> numbered) {
        this(rates, d -> floor, late, numbered);
    }

    public Dues(List<RateResponse> rates, java.util.function.Function<String, BigDecimal> floor, Late late,
            Map<String, String> numbered) {
        this.rates = rates;
        this.floor = floor;
        this.late = late;
        this.numbered = numbered;
    }

    /** The date a claim rounds by: its own, or for a correction that of the claim it corrects. */
    String roundingDate(ClaimResponse c) {
        if (c.corrects() != null && numbered != null) {
            String d = numbered.get(c.corrects());
            if (d != null) {
                return d;
            }
        }
        return c.date();
    }

    /**
     * The late charge on a figure of an OPEN claim of the given date: for each full 30 days the claim is past its
     * due-by (fixed when it was created), the late percent in force on that boundary date (the due-by plus 30, 60,
     * 90 ... days) of the figure plus the charges of the boundaries before it (compounding), each rounded by the claim's date against the policy date (see {@link #rounding}),
     * two decimals, and the charges added up; a boundary whose percent is 0.00 adds nothing. Zero when it is not
     * overdue by a full 30 days, and null when the figure is n/a.
     */
    public static BigDecimal lateCharge(BigDecimal figure, String date, String dueByDate, Late late) {
        if (figure == null) {
            return null;
        }
        BigDecimal total = BigDecimal.ZERO.setScale(2);
        if (late == null || late.today() == null || dueByDate == null) {
            return total;
        }
        LocalDate dueBy = LocalDate.parse(dueByDate);
        long days = ChronoUnit.DAYS.between(dueBy, LocalDate.parse(late.today()));
        long periods = days > 0 ? days / 30 : 0;
        RoundingMode mode = rounding(date, late);
        for (long k = 1; k <= periods; k++) {
            BigDecimal pct = late.pctOn(dueBy.plusDays(30 * k).toString());
            if (pct == null || pct.signum() == 0) {
                continue;
            }
            total = total.add(figure.add(total).multiply(pct).movePointLeft(2).setScale(2, mode));
        }
        return total;
    }

    /**
     * The date a claim's overdue and late charge count from: its due-by plus the grace days in force on its date
     * for the grade its person held on its date (the due-by itself when there is no grace); null when it has no due-by.
     */
    public static String graceDueBy(String dueBy, String grade, String date, Late late) {
        if (dueBy == null || late == null) {
            return dueBy;
        }
        int grace = late.graceOn(grade, date);
        return grace <= 0 ? dueBy : LocalDate.parse(dueBy).plusDays(grace).toString();
    }

    /** {@link #graceDueBy(String, String, String, Late)} of a claim of a person with the given grades. */
    public String graceDueBy(ClaimResponse c, List<GradeFrom> grades) {
        return graceDueBy(c.dueBy(), GradeFrom.on(grades, c.date()), c.date(), late);
    }

    /** Whether an open claim is overdue on today: its due-by plus its grace is before today. */
    public boolean overdue(ClaimResponse c, List<GradeFrom> grades, String today) {
        String by = graceDueBy(c, grades);
        return today != null && open(c) && by != null && by.compareTo(today) < 0;
    }

    /** A live figure raised to the floor; null (n/a) stays null. */
    public static BigDecimal floored(BigDecimal due, BigDecimal floor) {
        return due == null || floor == null || due.compareTo(floor) >= 0 ? due : floor.setScale(2);
    }

    /**
     * The date a person's cap is taken on: the date of their latest claim that counts among those given, else the
     * fallback (the sheet's today).
     */
    public static String capDate(java.util.Collection<ClaimResponse> claims, String fallback) {
        String latest = null;
        for (ClaimResponse c : claims) {
            if (counts(c) && c.date() != null && (latest == null || c.date().compareTo(latest) > 0)) {
                latest = c.date();
            }
        }
        return latest == null ? fallback : latest;
    }

    /** A due-total held to the cap (null: no cap); n/a (null) is not capped. */
    public static BigDecimal capped(BigDecimal dueTotal, BigDecimal cap) {
        return dueTotal == null || cap == null || dueTotal.compareTo(cap) <= 0 ? dueTotal : cap.setScale(2);
    }

    /**
     * A due-total held to the cap less the person's cut total (not below 0.00); null cap: no cap; n/a (null) is
     * not capped.
     */
    public static BigDecimal capped(BigDecimal dueTotal, BigDecimal cap, BigDecimal cutTotal) {
        if (cap == null || cutTotal == null) {
            return capped(dueTotal, cap);
        }
        return capped(dueTotal, cap.subtract(cutTotal).max(BigDecimal.ZERO));
    }

    /** Only open (OPEN or PENDING) and settled claims count toward claimed, due-total and the totals. */
    public static boolean counts(ClaimResponse c) {
        return open(c) || "SETTLED".equals(c.status());
    }

    /** An open claim: OPEN, or PENDING a steward's approval (which is handled like an OPEN one). */
    public static boolean open(ClaimResponse c) {
        return "OPEN".equals(c.status()) || "PENDING".equals(c.status());
    }

    /** Whether a statement's bound figure holds the claim: it is bound (a PENDING claim like any other). */
    public static boolean bound(ClaimResponse c) {
        return c.stated();
    }

    /**
     * Whether a claim counts toward the live due figures (due-totals, a period's total): it
     * counts, it is not deferred, and it is not an open claim, unbound by a statement, dated within one of the
     * given holds (a retired person's hold over every date). A person's own holds and a claim's own hold no
     * longer take it out of any total; they only matter to the pools' cuts.
     */
    public static boolean live(ClaimResponse c, java.util.List<net.officefloor.hq.app.person.HoldFrom> holds) {
        return counts(c) && !c.deferred()
                && !(open(c) && !c.stated() && net.officefloor.hq.app.person.HoldFrom.any(holds, c.date()));
    }

    /**
     * Whether a claim counts toward claimed (and the claimed-total): it counts and it is not deferred. A hold (the
     * person's or the claim's own) does not take a claim out of claimed; only its due figures leave the totals.
     */
    public static boolean claimedLive(ClaimResponse c) {
        return counts(c) && !c.deferred();
    }

    /**
     * The status a claim had at the end of a day (yyyy-mm-dd), as its status log records it (each line dated the
     * sheet's today when the change was made): the last line on or before that day; null when the claim was
     * added after it. A claim with no log at all is taken at its status now.
     */
    public static String statusAt(ClaimResponse c, String end) {
        java.util.List<String> log = c.log();
        if (log == null || log.isEmpty()) {
            return c.status();
        }
        String found = null;
        for (String line : log) { // "<STATUS> by <user> on <date> due=<due>"
            int on = line.lastIndexOf(" on ");
            String date = line.substring(on + 4, on + 14);
            if (date.compareTo(end) <= 0) {
                found = line.substring(0, line.indexOf(' '));
            }
        }
        return found;
    }

    /**
     * Whether a claim counts toward a period's due-total: by the live rules, taking the claim at the status it had at
     * the end of the period's last day (a claim added after then does not count).
     */
    public static boolean liveAt(ClaimResponse c, java.util.List<net.officefloor.hq.app.person.HoldFrom> holds,
            String end) {
        String status = statusAt(c, end);
        return status != null && live(c.withStatus(status), holds);
    }

    /** A claim that keeps a figure whatever the rates: settled with a fixed due, or bound by a statement. */
    static boolean kept(ClaimResponse c) {
        return (("SETTLED".equals(c.status()) || "VOID".equals(c.status())) && c.settledDue() != null) || (bound(c) && c.statedDue() != null);
    }

    /** The grade's rate in force on a date (yyyy-mm-dd): the latest from on or before it, unless its to-date has passed; when the sheet has none in force, its parent's, then the parent's parent, up to three levels up; null when none applies. */
    BigDecimal rateOn(String grade, String date) {
        return rateOn(grade, date, null);
    }

    /**
     * The grade's rate on a date for a claim with the given added mark (null: the rate in force, without regard to
     * forward-only rates): as {@link #rateOn(String, String)}, taking only the rates that apply to that claim — a
     * forward-only rate only to a claim added after it was saved, and an older version it replaced only to the
     * claims added before.
     */
    BigDecimal rateOn(String grade, String date, Long added) {
        int deepest = 0;
        for (RateResponse r : rates) {
            deepest = Math.max(deepest, r.depth());
        }
        for (int level = 0; level <= deepest; level++) {
            BigDecimal rate = rateOn(grade, date, added, level);
            if (rate != null) {
                return rate;
            }
        }
        return null; // neither the sheet nor any sheet it falls back to has one in force
    }

    /** The grade's rate in force on a date from the sheet's own rates (level 0) or those of a parent that many levels up. */
    private BigDecimal rateOn(String grade, String date, Long added, int level) {
        RateResponse found = null;
        for (RateResponse r : rates) {
            if (r.depth() == level && grade != null && r.grade().equals(grade) && r.appliesTo(added)
                    && (r.from() == null || r.from().compareTo(date) <= 0) && (found == null || later(r, found))) {
                found = r;
            }
        }
        if (found == null || (found.to() != null && found.to().compareTo(date) < 0)) {
            return null; // the rate that would apply ended before the date
        }
        return new BigDecimal(found.rate());
    }

    /** Whether a rate's from-date is after another's (one from the beginning of time is before every other). */
    private static boolean later(RateResponse r, RateResponse than) {
        return r.from() != null && (than.from() == null || r.from().compareTo(than.from()) > 0);
    }

    /**
     * What is due on a claim as the screen shows it: a settled claim's fixed due, else its figure (the
     * bound one, else the live one raised to the floor in force on its date) with the late charge of an open overdue
     * claim, worked out on that floored figure, added on top (a correction has neither floor nor charge).
     */
    public BigDecimal due(ClaimResponse c, List<GradeFrom> grades) {
        if (("SETTLED".equals(c.status()) || "VOID".equals(c.status())) && c.settledDue() != null) {
            return new BigDecimal(c.settledDue());
        }
        if (bound(c)) {
            // a statement binds the due as shown, late charge and floor included: it no longer follows today
            return c.statedDue() == null ? null : new BigDecimal(c.statedDue());
        }
        BigDecimal figure = figure(c, grades);
        if (figure == null || c.corrects() != null) {
            return figure; // a correction carries no floor and no late charge
        }
        // a deferred claim is not overdue, so carries no late charge until it is due again
        // the floor is applied first, and the late charge is worked out on the floored figure
        BigDecimal base = floored(figure, floor.apply(c.date()));
        return open(c) && !c.deferred() && !c.waived() ? base.add(lateCharge(base, c.date(), graceDueBy(c, grades), late)) : base;
    }

    /**
     * The figure under a claim's due, which a statement binds: the figure its last statement bound it to,
     * else its amount at its grade's rate in force on its date (not floored: the floor is applied in due(), before the late charge); null when n/a. A
     * settled claim's fixed due stands in for it.
     */
    public BigDecimal figure(ClaimResponse c, List<GradeFrom> grades) {
        if (("SETTLED".equals(c.status()) || "VOID".equals(c.status())) && c.settledDue() != null) {
            return new BigDecimal(c.settledDue());
        }
        if (bound(c)) {
            return c.statedDue() == null ? null : new BigDecimal(c.statedDue());
        }
        BigDecimal rate = rateOn(GradeFrom.on(grades, c.date()), c.date(), c.added());
        if (rate == null) {
            return null;
        }
        BigDecimal rounded = new BigDecimal(c.amount()).multiply(rate).movePointLeft(2)
                .setScale(2, rounding(roundingDate(c), late));
        return rounded; // the floor is applied in due(), before the late charge
    }

    /**
     * The holders' parts of the shared claims that count toward the live due figures, by person: each holder's part is
     * {@link #holderPart} (a settled claim keeps its parts frozen: its fixed due times their share divided by 100,
     * rounded half to even); a holder gains their parts and the claim's own person loses them.
     */
    public static Map<Long, BigDecimal> shareParts(List<ClaimResponse> claims,
            List<net.officefloor.hq.app.person.PersonResponse> people, Dues dues, String today) {
        return shareParts(claims, people, dues, today, c -> true);
    }

    /** {@link #shareParts(List, List, Dues, String)} over only the claims the filter takes (e.g. by status). */
    public static Map<Long, BigDecimal> shareParts(List<ClaimResponse> claims,
            List<net.officefloor.hq.app.person.PersonResponse> people, Dues dues, String today,
            java.util.function.Predicate<ClaimResponse> which) {
        Map<Long, net.officefloor.hq.app.person.PersonResponse> byId = new java.util.HashMap<>();
        for (net.officefloor.hq.app.person.PersonResponse p : people) {
            byId.put(p.id(), p);
        }
        Map<Long, BigDecimal> out = new java.util.HashMap<>();
        for (ClaimResponse c : claims) {
            if (c.shares() == null || c.shares().isEmpty() || !which.test(c)) {
                continue;
            }
            net.officefloor.hq.app.person.PersonResponse owner = byId.get(c.personId());
            if (owner == null || !live(c, owner.liveHolds(today))) {
                continue;
            }
            boolean frozen = ("SETTLED".equals(c.status()) || "VOID".equals(c.status())) && c.settledDue() != null;
            BigDecimal due = frozen ? new BigDecimal(c.settledDue()) : null;
            for (net.officefloor.hq.app.claim.ClaimShare s : c.shares()) {
                net.officefloor.hq.app.person.PersonResponse holder = byId.get(s.personId());
                if (holder == null) {
                    continue;
                }
                // a settled claim keeps its parts frozen (of its fixed due); else the holder's own grade's rate
                BigDecimal part = frozen ? part(due, new BigDecimal(s.share()))
                        : dues.holderPart(c, holder.grades(), new BigDecimal(s.share()));
                if (part == null) {
                    continue; // no rate for the holder's grade: a part of 0.00, leaving an n/a due-total n/a
                }
                out.merge(s.personId(), part, BigDecimal::add);
                out.merge(c.personId(), part.negate(), BigDecimal::add);
            }
        }
        return out;
    }

    /**
     * A holder's part of a live shared claim: its amount times the share divided by 100, times the rate of the grade
     * the holder held on the claim's date in force on that date divided by 100, rounded like the claim; null (a
     * part of 0.00) when that grade has no rate.
     */
    public BigDecimal holderPart(ClaimResponse c, List<GradeFrom> holderGrades, BigDecimal share) {
        BigDecimal rate = rateOn(GradeFrom.on(holderGrades, c.date()), c.date(), c.added());
        if (rate == null) {
            return null;
        }
        return new BigDecimal(c.amount()).multiply(share).multiply(rate).movePointLeft(4)
                .setScale(2, rounding(roundingDate(c), late));
    }

    /** A holder's part of a due: the due times the share divided by 100, rounded half to even to two decimals. */
    public static BigDecimal part(BigDecimal due, BigDecimal share) {
        return due.multiply(share).movePointLeft(2).setScale(2, RoundingMode.HALF_EVEN);
    }

    /**
     * The due-total of a person's claims; null (n/a) when the grade in force today has no rate in force
     * today and no claim keeps a figure or has one at a grade the person held before or after today's, or
     * on or before today (under a rate whose to-date has since passed).
     */
    BigDecimal dueTotal(List<ClaimResponse> claims, List<GradeFrom> grades, String today) {
        List<ClaimResponse> counting = claims.stream().filter(Dues::counts).toList();
        String gradeToday = GradeFrom.on(grades, today);
        if (rateOn(gradeToday, today) == null && counting.stream().noneMatch(c -> kept(c)
                || ((!java.util.Objects.equals(GradeFrom.on(grades, c.date()), gradeToday) || c.date().compareTo(today) <= 0)
                        && figure(c, grades) != null))) {
            return null;
        }
        BigDecimal sum = BigDecimal.ZERO.setScale(2);
        for (ClaimResponse c : counting) {
            BigDecimal d = due(c, grades);
            if (d != null) {
                sum = sum.add(d);
            }
        }
        return sum;
    }
}
