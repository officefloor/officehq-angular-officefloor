package net.officefloor.hq.app.rollup;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.claim.Claim;
import net.officefloor.hq.app.claim.ClaimStatus;
import net.officefloor.hq.app.claim.ClaimStore;
import net.officefloor.hq.app.claim.LateCharge;
import net.officefloor.hq.app.claim.Rounding;
import net.officefloor.hq.app.person.GradeFrom;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonStore;
import net.officefloor.hq.app.rate.Rate;
import net.officefloor.hq.app.rate.RateStore;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.sheet.SheetStore;
import org.springframework.stereotype.Service;

/**
 * The sheet's roll-up: each person's claimed and due-total, and the sheet's totals. A change takes a
 * {@link #snapshot} before it writes and calls {@link #report} after its own audit lines: one ROLLUP
 * line per person whose figures moved (people in list order; a new person counts as
 * moved), then a TOTALS line when the sheet's totals moved.
 */
@Service
public class Rollup {

    /**
     * A person's figures: claimed (two decimals), due-total (two decimals, or n/a) and overdue-total (two
     * decimals: the dues, late charges included, of their counted claims that are overdue; not capped).
     */
    public record Figures(String name, String claimed, String dueTotal, String overdueTotal, int score,
            String settledTotal, String openTotal, String cutTotal) {
        public Figures(String name, String claimed, String dueTotal, String overdueTotal) {
            this(name, claimed, dueTotal, overdueTotal, 0, "0.00", "0.00", "0.00");
        }
    }

    /**
     * A person's score: their settled figures (uncapped; SETTLED claims that correct nothing) as money divided by 100, minus 5 for every overdue
     * claim that counts, rounded half to even to a whole number.
     */
    static int score(BigDecimal settled, int overdueCount) {
        return settled.divide(BigDecimal.valueOf(100)).subtract(BigDecimal.valueOf(5L * overdueCount))
                .setScale(0, RoundingMode.HALF_EVEN).intValueExact();
    }

    /** The sheet's figures at one moment, people by id in list order. */
    public record Snapshot(Map<Long, Figures> people, String claimedTotal, String dueTotal, String overdueTotal) {
    }

    private final PersonStore people;
    private final ClaimStore claims;
    private final RateStore rates;
    private final SheetStore sheets;
    private final Audit audit;
    private final SettingsStore settings;
    private final net.officefloor.hq.app.pool.PoolStore pools;

    public Rollup(PersonStore people, ClaimStore claims, RateStore rates, SheetStore sheets, Audit audit,
            SettingsStore settings, net.officefloor.hq.app.pool.PoolStore pools) {
        this.settings = settings;
        this.pools = pools;
        this.people = people;
        this.claims = claims;
        this.rates = rates;
        this.sheets = sheets;
        this.audit = audit;
    }

    /** What a claim's due depends on, read once per sheet. */
    private final class Context {
        final String today;
        final java.time.LocalDate todayDate;
        final List<Rate> rateList;
        /** The rates as the claims see them (a forward-only rate only by claims added after it was saved). */
        final List<Rate> rateWindows;
        private final Map<Long, List<Rate>> seen = new java.util.HashMap<>();
        final List<Claim> claimList;
        final SettingsStore.History floors;
        final SettingsStore.History latePcts;
        final java.util.function.BiFunction<String, java.time.LocalDate, Integer> graceOn;
        final java.time.LocalDate policy;
        final SettingsStore.History roundings;

        Context(String sheetId) {
            today = sheets.today(sheetId).toString();
            todayDate = java.time.LocalDate.parse(today);
            rateWindows = rates.effectiveWindows(sheetId); // its parents' rates fill in where it has none
            rateList = RateStore.inForce(rateWindows);
            claimList = claims.list(sheetId);
            // a claim's floor is the one in force on its date; its late percent the one in force on each 30-day boundary
            floors = settings.history(sheetId, SettingsStore.FLOOR);
            latePcts = settings.history(sheetId, SettingsStore.LATE_PCT);
            // a grade's grace in force on a claim's date shifts when it is overdue (its due-by stays as it is)
            Map<String, SettingsStore.History> graces = new java.util.HashMap<>();
            for (String g : SettingsStore.GRADES) {
                graces.put(g, settings.history(sheetId, SettingsStore.graceKey(g)));
            }
            graceOn = (g, d) -> {
                SettingsStore.History h = graces.get(g);
                return h == null ? null : h.daysOn(d, null);
            };
            policy = claims.policyDate(sheetId);
            roundings = settings.history(sheetId, SettingsStore.ROUNDING);
        }

        /** The rates the claim sees. */
        List<Rate> ratesOf(Claim c) {
            return seen.computeIfAbsent(c.addedSeq(), seq -> RateStore.seenBy(rateWindows, seq));
        }

        String overdueFrom(Claim c, String grade) {
            return SettingsStore.overdueFrom(c.dueBy(), c.date(), grade, graceOn);
        }

        /** A claim's due under the given rates: its figure, late charge and floor; null when none. */
        BigDecimal due(Claim c, String grade, List<Rate> under) {
            RoundingMode rounding = Rounding.of(Rounding.dateOf(c, claimList), policy, roundings);
            BigDecimal figure = figure(c, under, grade, rounding);
            if (c.due() == null && !c.stated() && !c.correction()) {
                // a statement binds the due as shown, late charge and floor included
                // the floor in force on its date first, then the late charge worked out on the floored figure
                figure = SettingsStore.floored(figure,
                        floors.decimalOn(java.time.LocalDate.parse(c.date()), SettingsStore.DEFAULT_FLOOR));
                figure = c.waived() ? figure : LateCharge.withCharge(figure, c.status(), overdueFrom(c, grade), todayDate,
                        d -> latePcts.decimalOn(d, SettingsStore.DEFAULT_LATE_PCT), rounding);
            }
            return figure;
        }
    }

    /** A rate preview: how many claims' dues would change and the sum of the changes. */
    public record Preview(int count, String diff) {
    }

    /**
     * How many OPEN and PENDING claims of people on the grade (in force on the claim's date) would show a
     * different due were the rate to apply to the grade on every date, and the sum of the differences
     * (new minus current). Nothing is written.
     */
    public Preview preview(String sheetId, String grade, BigDecimal rate) {
        Context ctx = new Context(sheetId);
        List<Rate> candidate = new java.util.ArrayList<>();
        for (Rate r : ctx.rateList) {
            if (!r.grade().equals(grade)) {
                candidate.add(r);
            }
        }
        candidate.add(new Rate(grade, rate.setScale(2).toPlainString(), null, null));
        Map<Long, Person> byId = new java.util.HashMap<>();
        for (Person p : people.list(sheetId)) {
            byId.put(p.id(), p);
        }
        int count = 0;
        BigDecimal diff = BigDecimal.ZERO.setScale(2);
        for (Claim c : ctx.claimList) {
            Person p = byId.get(c.personId());
            if (p == null || !ClaimStatus.open(c.status()) || !grade.equals(GradeFrom.on(p.grades(), c.date()))) {
                continue;
            }
            BigDecimal now = ctx.due(c, grade, ctx.ratesOf(c));
            BigDecimal then = ctx.due(c, grade, candidate);
            BigDecimal a = now == null ? BigDecimal.ZERO : now;
            BigDecimal b = then == null ? BigDecimal.ZERO : then;
            if (!Objects.equals(now == null ? null : now.setScale(2, RoundingMode.HALF_EVEN),
                    then == null ? null : then.setScale(2, RoundingMode.HALF_EVEN))) {
                count++;
                diff = diff.add(b.subtract(a));
            }
        }
        return new Preview(count, text(diff));
    }

    public Snapshot snapshot(String sheetId) {
        Context ctx = new Context(sheetId);
        String today = ctx.today;
        List<Rate> rateList = ctx.rateList;
        List<Claim> claimList = ctx.claimList;
        SettingsStore.History caps = settings.history(sheetId, SettingsStore.CAP);
        Map<Long, Figures> figures = new LinkedHashMap<>();
        BigDecimal claimedTotal = BigDecimal.ZERO.setScale(2);
        List<BigDecimal> dueFigures = new java.util.ArrayList<>();
        List<BigDecimal> overdueFigures = new java.util.ArrayList<>();
        List<Person> everyone = people.list(sheetId);
        Map<Long, BigDecimal[]> splitParts = new java.util.HashMap<>();
        Map<Long, BigDecimal> parts = shareParts(ctx, everyone, splitParts);
        // the cap covers each person's due-total plus their cut total
        Map<Long, BigDecimal> cuts = net.officefloor.hq.app.pool.PoolCuts.personCuts(pools.list(sheetId),
                settings.pot(sheetId), everyone, today);
        for (Person p : everyone) {
            BigDecimal claimed = BigDecimal.ZERO.setScale(2);
            BigDecimal due = BigDecimal.ZERO.setScale(2);
            BigDecimal overdue = BigDecimal.ZERO.setScale(2);
            BigDecimal settled = BigDecimal.ZERO.setScale(2);
            // the settled-total and open-total as the screen shows them (corrections included, not capped)
            BigDecimal settledTotal = BigDecimal.ZERO.setScale(2);
            BigDecimal openTotal = BigDecimal.ZERO.setScale(2);
            int overdueCount = 0;
            boolean anyFigure = false;
            String latest = null; // the date of their latest claim that counts: the cap in force on it applies
            for (Claim c : claimList) {
                if (c.personId() != p.id()) {
                    continue;
                }
                // a held claim stays in claimed; corrections are left out of claimed
                if (ClaimStatus.countsClaimed(c, p, today) && (c.corrects() == null || c.corrects().isBlank())) {
                    claimed = claimed.add(new BigDecimal(c.amount()));
                }
                if (!ClaimStatus.counts(c, p, today)) {
                    continue;
                }
                if (latest == null || c.date().compareTo(latest) > 0) {
                    latest = c.date();
                }
                String grade = GradeFrom.on(p.grades(), c.date());
                BigDecimal figure = ctx.due(c, grade, ctx.ratesOf(c));
                String overdueFrom = ctx.overdueFrom(c, grade);
                if (overdue(c, overdueFrom, today)) {
                    overdueCount++;
                }
                // a correction is left out of the settled figures
                if (figure != null && ClaimStatus.SETTLED.equals(c.status())
                        && (c.corrects() == null || c.corrects().isBlank())) {
                    settled = settled.add(figure.setScale(2, RoundingMode.HALF_EVEN));
                }
                if (figure != null) {
                    if (ClaimStatus.SETTLED.equals(c.status())) {
                        settledTotal = settledTotal.add(figure.setScale(2, RoundingMode.HALF_EVEN));
                    } else {
                        openTotal = openTotal.add(figure.setScale(2, RoundingMode.HALF_EVEN));
                    }
                    due = due.add(figure);
                    anyFigure = true;
                    if (overdue(c, overdueFrom, today)) {
                        overdue = overdue.add(figure);
                    }
                }
            }
            // a share's part moves from the claim's own person to its holder
            BigDecimal[] split = splitParts.get(p.id());
            if (split != null) {
                settledTotal = settledTotal.add(split[0]);
                openTotal = openTotal.add(split[1]);
            }
            BigDecimal part = parts.get(p.id());
            if (part != null) {
                due = due.add(part);
                anyFigure = true;
            }
            // n/a when the grade in force today has no rate today and no counted claim has a figure
            boolean na = !anyFigure && rateOn(rateList, p.grade(), today) == null;
            BigDecimal cap = caps.decimalOn(java.time.LocalDate.parse(latest == null ? today : latest), null);
            due = SettingsStore.capped(due, cap, cuts.get(p.id())); // at most the cap less their cut total
            claimedTotal = claimedTotal.add(claimed);
            overdueFigures.add(overdue);
            if (!na) {
                dueFigures.add(due);
            }
            figures.put(p.id(), new Figures(p.name(), text(claimed), na ? "n/a" : text(due), text(overdue),
                    score(settled, overdueCount), text(settledTotal), text(openTotal),
                    text(cuts.getOrDefault(p.id(), BigDecimal.ZERO))));
        }
        return new Snapshot(figures, text(claimedTotal), text(trimmedSum(dueFigures)),
                text(trimmedSum(overdueFigures)));
    }

    /**
     * The parts of the shared claims that count, by person: each holder gains the claim's amount times their
     * share divided by 100 times the rate of their own grade in force on the claim's date divided by 100
     * (rounded like the claim; nothing when their grade has no rate), and the claim's own person loses the
     * holders' parts. A SETTLED claim keeps its parts as frozen: its frozen due times each share divided by 100. A
     * person with no part in any counted shared claim with a figure is left out.
     */
    private Map<Long, BigDecimal> shareParts(Context ctx, List<Person> everyone) {
        return shareParts(ctx, everyone, new java.util.HashMap<>());
    }

    /** As {@link #shareParts(Context, List)}, also gathering each person's parts split into settled [0] and open [1]. */
    private Map<Long, BigDecimal> shareParts(Context ctx, List<Person> everyone, Map<Long, BigDecimal[]> split) {
        Map<Long, Person> byId = new java.util.HashMap<>();
        for (Person p : everyone) {
            byId.put(p.id(), p);
        }
        Map<Long, BigDecimal> parts = new java.util.HashMap<>();
        for (Claim c : ctx.claimList) {
            Person owner = byId.get(c.personId());
            if (c.shares().isEmpty() || owner == null || !ClaimStatus.counts(c, owner, ctx.today)) {
                continue;
            }
            BigDecimal figure = ctx.due(c, GradeFrom.on(owner.grades(), c.date()), ctx.ratesOf(c));
            if (figure == null) {
                continue;
            }
            // a settled claim keeps its parts as frozen: its frozen due times the share
            boolean frozen = ClaimStatus.SETTLED.equals(c.status());
            RoundingMode rounding = Rounding.of(Rounding.dateOf(c, ctx.claimList), ctx.policy, ctx.roundings);
            BigDecimal given = BigDecimal.ZERO.setScale(2);
            for (net.officefloor.hq.app.claim.ClaimShare s : c.shares()) {
                Person holder = byId.get(s.personId());
                if (holder == null) {
                    continue;
                }
                BigDecimal part;
                if (frozen) {
                    part = partOf(figure, s.share());
                } else {
                    // the holder's own grade's rate in force on the claim's date; 0.00 when none
                    BigDecimal rate = rateOn(ctx.ratesOf(c), GradeFrom.on(holder.grades(), c.date()), c.date());
                    if (rate == null) {
                        continue;
                    }
                    part = holderPart(c.amount(), s.share(), rate, rounding);
                }
                parts.merge(s.personId(), part, BigDecimal::add);
                addSplit(split, s.personId(), frozen, part);
                given = given.add(part);
            }
            parts.merge(owner.id(), given.negate(), BigDecimal::add);
            addSplit(split, owner.id(), frozen, given.negate());
        }
        return parts;
    }

    private static void addSplit(Map<Long, BigDecimal[]> split, long id, boolean settled, BigDecimal part) {
        BigDecimal[] s = split.computeIfAbsent(id, k -> new BigDecimal[] { BigDecimal.ZERO.setScale(2), BigDecimal.ZERO.setScale(2) });
        s[settled ? 0 : 1] = s[settled ? 0 : 1].add(part);
    }

    /** The person's net part (two decimals) of the shared claims that count on the sheet's today; zero when none. */
    public BigDecimal sharePart(String sheetId, long personId) {
        BigDecimal part = shareParts(new Context(sheetId), people.list(sheetId)).get(personId);
        return part == null ? BigDecimal.ZERO.setScale(2) : part;
    }

    /** A holder's part of a claim's due: the due times the share divided by 100, rounded half to even. */
    public static BigDecimal partOf(BigDecimal due, String share) {
        return due.setScale(2, RoundingMode.HALF_EVEN).multiply(new BigDecimal(share))
                .divide(BigDecimal.valueOf(100)).setScale(2, RoundingMode.HALF_EVEN);
    }

    /** A holder's part of an open claim: the amount times the share / 100 times the holder's rate / 100, rounded like the claim. */
    static BigDecimal holderPart(String amount, String share, BigDecimal rate, RoundingMode rounding) {
        return new BigDecimal(amount).multiply(new BigDecimal(share)).multiply(rate)
                .divide(BigDecimal.valueOf(10000)).setScale(2, rounding);
    }

    /** A steward's dashboard: how many PENDING and REVIEW claims, and how many counted claims are overdue. */
    public record Dashboard(int pending, int review, int overdue) {
    }

    /** The sheet's dashboard counts, over its people's claims, as of the sheet's today. */
    public Dashboard dashboard(String sheetId) {
        Context ctx = new Context(sheetId);
        Map<Long, Person> byId = new java.util.HashMap<>();
        for (Person p : people.list(sheetId)) {
            byId.put(p.id(), p);
        }
        int pending = 0;
        int review = 0;
        int overdue = 0;
        for (Claim c : ctx.claimList) {
            Person p = byId.get(c.personId());
            if (p == null) {
                continue;
            }
            if (ClaimStatus.PENDING.equals(c.status())) {
                pending++;
            } else if (ClaimStatus.REVIEW.equals(c.status())) {
                review++;
            }
            if (ClaimStatus.counts(c, p, ctx.today)
                    && overdue(c, ctx.overdueFrom(c, GradeFrom.on(p.grades(), c.date())), ctx.today)) {
                overdue++;
            }
        }
        return new Dashboard(pending, review, overdue);
    }

    /** The figures added up, leaving out the single highest and single lowest when there are three or more. */
    private static BigDecimal trimmedSum(List<BigDecimal> figures) {
        BigDecimal sum = BigDecimal.ZERO.setScale(2);
        for (BigDecimal f : figures) {
            sum = sum.add(f);
        }
        if (figures.size() >= 3) {
            sum = sum.subtract(java.util.Collections.max(figures)).subtract(java.util.Collections.min(figures));
        }
        return sum;
    }

    /** Audit the figures that moved since the snapshot taken before the change. */
    public void report(String sheetId, String user, Snapshot before) {
        Snapshot after = snapshot(sheetId);
        String head = " sheet=" + sheetId + " by=" + user;
        for (Map.Entry<Long, Figures> e : after.people().entrySet()) {
            Figures was = before.people().get(e.getKey());
            Figures now = e.getValue();
            if (was == null || !was.claimed().equals(now.claimed()) || !was.dueTotal().equals(now.dueTotal())
                    || !was.overdueTotal().equals(now.overdueTotal())) {
                audit.record("ROLLUP" + head + " person=" + now.name() + " claimed=" + now.claimed() + " due-total="
                        + now.dueTotal() + " overdue-total=" + now.overdueTotal());
            }
        }
        if (!Objects.equals(before.claimedTotal(), after.claimedTotal())
                || !Objects.equals(before.dueTotal(), after.dueTotal())
                || !Objects.equals(before.overdueTotal(), after.overdueTotal())) {
            audit.record("TOTALS" + head + " claimed-total=" + after.claimedTotal() + " due-total="
                    + after.dueTotal() + " overdue-total=" + after.overdueTotal());
        }
        alerts(sheetId, head, before, after);
    }

    /**
     * After the roll-up lines: an ALERT line, in list order, for each person whose due-total went from at or
     * below the sheet's alert threshold (or no due-total) to above it. None when the threshold is off.
     */
    public void alerts(String sheetId, String head, Snapshot before, Snapshot after) {
        BigDecimal threshold = settings.alertThreshold(sheetId);
        if (threshold == null) {
            return;
        }
        for (Map.Entry<Long, Figures> e : after.people().entrySet()) {
            Figures was = before == null ? null : before.people().get(e.getKey());
            Figures now = e.getValue();
            if (above(now, threshold) && !above(was, threshold)) {
                audit.record("ALERT" + head + " name=" + now.name() + " due-total=" + now.dueTotal());
            }
        }
    }

    private static boolean above(Figures f, BigDecimal threshold) {
        if (f == null || "n/a".equals(f.dueTotal())) {
            return false;
        }
        return new BigDecimal(f.dueTotal()).compareTo(threshold) > 0;
    }

    /** Whether a claim is overdue: OPEN or PENDING and due by a date (plus its grade's grace) before the sheet's today. */
    private static boolean overdue(Claim c, String overdueFrom, String today) {
        return ClaimStatus.open(c.status()) && !c.deferredOn(today) && overdueFrom != null && overdueFrom.compareTo(today) < 0;
    }

    /** The figure under a claim's late charge: settled due, else stated due (as shown, charge included), else its rate figure (no floor); null when none. */
    private static BigDecimal figure(Claim c, List<Rate> rateList, String grade, RoundingMode rounding) {
        if (c.due() != null) {
            return new BigDecimal(c.due());
        }
        if (c.stated()) { // a statement binds a PENDING claim like any other that counts
            return c.statedDue() == null ? null : new BigDecimal(c.statedDue());
        }
        BigDecimal rate = rateOn(rateList, grade, c.date());
        if (rate == null) {
            return null;
        }
        return new BigDecimal(c.amount()).multiply(rate).divide(BigDecimal.valueOf(100))
                .setScale(2, rounding);
    }

    /** The grade's rate in force on the date (latest from-date on or before it; none = from the start),
     * null when none applies or that rate's to-date is before the date. */
    private static BigDecimal rateOn(List<Rate> rateList, String grade, String date) {
        if (grade == null) {
            return null;
        }
        Rate best = null;
        for (Rate r : rateList) {
            if (!r.grade().equals(grade) || (r.from() != null && r.from().compareTo(date) > 0)) {
                continue;
            }
            if (best == null || (best.from() == null ? "" : best.from())
                    .compareTo(r.from() == null ? "" : r.from()) < 0) {
                best = r;
            }
        }
        if (best == null || (best.to() != null && best.to().compareTo(date) < 0)) {
            return null; // none, or the one that would apply ended before the date
        }
        return new BigDecimal(best.rate());
    }

    private static String text(BigDecimal v) {
        return v.setScale(2, RoundingMode.HALF_EVEN).toPlainString();
    }
}
