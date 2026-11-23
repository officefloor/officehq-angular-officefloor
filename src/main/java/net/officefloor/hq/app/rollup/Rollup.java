package net.officefloor.hq.app.rollup;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.claim.Claim;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.claim.Dues;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.pool.PoolCuts;
import net.officefloor.hq.app.rate.Rate;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.hq.app.sheet.SheetRepository;
import org.springframework.stereotype.Service;

/**
 * The sheet's figures — each person's claimed and due-total, and the sheet's totals — as the screen
 * shows them. A change takes a {@link Snapshot} before it alters the store and calls
 * {@link #record} after its own audit line: one ROLLUP line per person whose figures moved (people
 * in the order they were added; a new person counts as moved), then a TOTALS line when the sheet's
 * totals moved. A change that moves only someone's overdue-total (a new today, say) counts as moved.
 */
@Service
public class Rollup {

    /**
     * One person's figures; {@code due} (held to the sheet's cap) null is n/a; {@code overdue} is the
     * due of their counted claims that are overdue (a claim without a figure adds nothing).
     */
    public record Figures(String name, BigDecimal claimed, BigDecimal due, BigDecimal overdue, List<String> aliases,
            int overdueCount, BigDecimal settled, BigDecimal open, BigDecimal cut) {
    }

    /** The sheet's figures at one moment, people in the order they were added. */
    public record Snapshot(Map<Long, Figures> people) {
        BigDecimal claimedTotal() {
            return people.values().stream().map(Figures::claimed).reduce(BigDecimal.ZERO.setScale(2), BigDecimal::add);
        }

        public BigDecimal dueTotal() {
            return trimmedSum(people.values().stream().map(Figures::due).filter(Objects::nonNull).toList());
        }

        public BigDecimal overdueTotal() {
            return trimmedSum(people.values().stream().map(Figures::overdue).toList());
        }

        /** Everyone's settled-total added up, trimmed. */
        public BigDecimal settledTotal() {
            return trimmedSum(people.values().stream().map(Figures::settled).toList());
        }

        /** Everyone's open-total added up, trimmed. */
        public BigDecimal openTotal() {
            return trimmedSum(people.values().stream().map(Figures::open).toList());
        }

        /** Everyone's cut total added up (0.00 for a person with no cut), trimmed. */
        public BigDecimal cutTotal() {
            return trimmedSum(people.values().stream().map(Figures::cut).toList());
        }

        /** The figures added up, leaving out the single highest and single lowest when there are three or more. */
        public static BigDecimal trimmedSum(List<BigDecimal> figures) {
            BigDecimal total = figures.stream().reduce(BigDecimal.ZERO.setScale(2), BigDecimal::add);
            if (figures.size() >= 3) {
                total = total.subtract(figures.stream().max(BigDecimal::compareTo).orElseThrow())
                        .subtract(figures.stream().min(BigDecimal::compareTo).orElseThrow());
            }
            return total;
        }
    }

    private final PersonRepository people;
    private final ClaimRepository claims;
    private final RateRepository rates;
    private final SheetRepository sheets;
    private final SettingsRepository settings;
    private final Audit audit;
    private final PoolCuts poolCuts;

    public Rollup(PersonRepository people, ClaimRepository claims, RateRepository rates, SheetRepository sheets,
            SettingsRepository settings, Audit audit, PoolCuts poolCuts) {
        this.poolCuts = poolCuts;
        this.settings = settings;
        this.people = people;
        this.claims = claims;
        this.rates = rates;
        this.sheets = sheets;
        this.audit = audit;
    }

    /** The sheet's figures as the store holds them now. */
    public Snapshot snapshot(String sheetId) {
        LocalDate today = sheets.find(sheetId).map(Sheet::today).orElse(null);
        RateRepository.RateBook book = rates.book(sheetId);
        List<Claim> sheetClaims = claims.list(sheetId);
        var floor = settings.floor(sheetId);
        Dues.Late late = settings.late(sheetId, today);
        var capOn = settings.capOn(sheetId);
        Map<Long, BigDecimal> cutTotals = poolCuts.personTotals(sheetId);
        Map<Long, Figures> out = new LinkedHashMap<>();
        List<Person> sheetPeople = people.list(sheetId);
        Map<Long, BigDecimal> parts = shareParts(sheetPeople, sheetClaims, today, book, floor, late);
        Map<Long, BigDecimal> settledParts = shareParts(sheetPeople, sheetClaims, today, book, floor, late,
                c -> c.status() == net.officefloor.hq.app.claim.ClaimStatus.SETTLED);
        Map<Long, BigDecimal> openParts = shareParts(sheetPeople, sheetClaims, today, book, floor, late,
                c -> c.status().isOpen());
        for (Person p : sheetPeople) {
            List<Claim> theirs = new ArrayList<>();
            for (Claim c : sheetClaims) {
                if (c.personId() == p.id()) {
                    theirs.add(c);
                }
            }
            var leftOut = p.leftOutLive(today);
            BigDecimal claimed = BigDecimal.ZERO.setScale(2);
            BigDecimal overdue = BigDecimal.ZERO.setScale(2);
            BigDecimal settled = BigDecimal.ZERO.setScale(2);
            BigDecimal open = BigDecimal.ZERO.setScale(2);
            int overdueCount = 0;
            boolean retiredNow = p.retiredOn(today);
            for (Claim c : theirs) {
                if (c.corrects() == null && Dues.countsClaimed(c, date -> retiredNow)) {
                    claimed = claimed.add(c.amount()); // a correction is left out of claimed; a hold is not
                }
                if (Dues.countsLive(c, leftOut)) {
                    if (c.status() == net.officefloor.hq.app.claim.ClaimStatus.SETTLED || c.status().isOpen()) {
                        BigDecimal d = Dues.due(c, rateOn(book.rates(c.id()), p.gradeOn(c.date()), c.date()), floor, late);
                        if (d != null) {
                            if (c.status() == net.officefloor.hq.app.claim.ClaimStatus.SETTLED) {
                                settled = settled.add(d);
                            } else {
                                open = open.add(d);
                            }
                        }
                    }
                    if (Dues.overdue(c, late)) {
                        overdueCount++;
                        BigDecimal d = Dues.due(c, rateOn(book.rates(c.id()), p.gradeOn(c.date()), c.date()), floor, late);
                        if (d != null) {
                            overdue = overdue.add(d);
                        }
                    }
                }
            }
            BigDecimal due = Dues.totalFor(theirs, leftOut, today,
                    (c, date) -> rateOn(book.rates(c == null ? null : c.id()), p.gradeOn(date), date), floor, late,
                    date -> !p.gradeOn(date).equals(p.gradeOn(today)));
            BigDecimal part = parts.get(p.id());
            if (part != null && (due != null || part.signum() > 0)) { // a holder with no due-total of their own gets their part
                due = (due == null ? BigDecimal.ZERO.setScale(2) : due).add(part);
            }
            out.put(p.id(), new Figures(p.name(), claimed.setScale(2), Dues.capped(due, capOn.apply(Dues.latestCounted(theirs, leftOut)), cutTotals.getOrDefault(p.id(), BigDecimal.ZERO)), overdue.setScale(2),
                    p.aliases() == null ? List.of() : List.copyOf(p.aliases()), overdueCount,
                    settled.add(settledParts.getOrDefault(p.id(), BigDecimal.ZERO)).setScale(2),
                    open.add(openParts.getOrDefault(p.id(), BigDecimal.ZERO)).setScale(2),
                    cutTotals.getOrDefault(p.id(), BigDecimal.ZERO).setScale(2)));
        }
        return new Snapshot(out);
    }

    /**
     * How shared claims move each person's due-total: for each claim that counts (as its own person's claims count) and
     * has a due, each holder's part (the amount times their share divided by 100, times the rate of the holder's own
     * grade in force on the claim's date divided by 100, rounded like the claim, 0.00 with no rate; a settled claim's
     * parts frozen as its fixed due times the share, rounded half to even) is added to the
     * holder and taken from the claim's own person. People with no shared claim are absent.
     */
    public static Map<Long, BigDecimal> shareParts(List<Person> sheetPeople, List<Claim> sheetClaims, LocalDate today,
            RateRepository.RateBook book, java.util.function.Function<LocalDate, BigDecimal> floor, Dues.Late late) {
        return shareParts(sheetPeople, sheetClaims, today, book, floor, late, c -> true);
    }

    /** As {@link #shareParts(List, List, LocalDate, RateRepository.RateBook, java.util.function.Function, Dues.Late)}, over only the claims {@code which} picks. */
    public static Map<Long, BigDecimal> shareParts(List<Person> sheetPeople, List<Claim> sheetClaims, LocalDate today,
            RateRepository.RateBook book, java.util.function.Function<LocalDate, BigDecimal> floor, Dues.Late late,
            java.util.function.Predicate<Claim> which) {
        Map<Long, Person> byId = new LinkedHashMap<>();
        for (Person p : sheetPeople) {
            byId.put(p.id(), p);
        }
        Map<Long, BigDecimal> parts = new LinkedHashMap<>();
        for (Claim c : sheetClaims) {
            Person owner = byId.get(c.personId());
            if (owner == null || !which.test(c) || c.shares() == null || c.shares().isEmpty() || !Dues.countsLive(c, owner.leftOutLive(today))) {
                continue;
            }
            BigDecimal d = Dues.due(c, rateOn(book.rates(c.id()), owner.gradeOn(c.date()), c.date()), floor, late);
            if (d == null) {
                continue;
            }
            for (var share : c.shares()) {
                Person holder = byId.get(share.personId());
                if (holder == null) {
                    continue;
                }
                BigDecimal part;
                if (Dues.partsFrozen(c)) {
                    part = share.partOf(d); // a settled claim keeps its parts as frozen
                } else {
                    Rate rate = rateOn(book.rates(c.id()), holder.gradeOn(c.date()), c.date());
                    part = share.partOf(c.amount(), rate == null ? null : rate.pct(), Dues.rounding(c, late));
                }
                parts.merge(share.personId(), part, BigDecimal::add);
                parts.merge(owner.id(), part.negate(), BigDecimal::add);
            }
        }
        return parts;
    }

    /**
     * The sheet's figures per grade and per status: for each grade (in force on the sheet's today) the due-totals of
     * the people on it added up (retired people and n/a left out), for each status how many claims have it, and how
     * many of the claims that count are overdue (everyone's added up).
     */
    public record Breakdown(Map<String, BigDecimal> gradeDue, Map<String, Integer> statusCounts, int overdueCount) {
    }

    /** The sheet's {@link Breakdown} as the store holds it now. */
    public Breakdown breakdown(String sheetId) {
        LocalDate today = sheets.find(sheetId).map(Sheet::today).orElse(null);
        Snapshot figures = snapshot(sheetId);
        Map<String, BigDecimal> gradeDue = new LinkedHashMap<>();
        for (Person p : people.list(sheetId)) {
            if (p.retired()) {
                continue;
            }
            Figures f = figures.people().get(p.id());
            BigDecimal due = f == null || f.due() == null ? BigDecimal.ZERO : f.due();
            gradeDue.merge(p.gradeOn(today), due.setScale(2), BigDecimal::add);
        }
        Map<String, Integer> statusCounts = new LinkedHashMap<>();
        for (Claim c : claims.list(sheetId)) {
            statusCounts.merge(c.status().name(), 1, Integer::sum);
        }
        int overdueCount = figures.people().values().stream().mapToInt(Figures::overdueCount).sum();
        return new Breakdown(gradeDue, statusCounts, overdueCount);
    }

    /** A rate preview: how many open claims would show a different due, and the sum of (new due minus current due). */
    public record Preview(int count, BigDecimal diff) {
    }

    /**
     * What the OPEN and PENDING claims of people on {@code grade} (the grade in force on each claim's date) would show
     * if {@code pct} applied to that grade on every date. A claim bound by a statement keeps its figure; nothing is stored.
     */
    public Preview preview(String sheetId, String grade, BigDecimal pct) {
        LocalDate today = sheets.find(sheetId).map(Sheet::today).orElse(null);
        RateRepository.RateBook book = rates.book(sheetId);
        List<Claim> sheetClaims = claims.list(sheetId);
        var floor = settings.floor(sheetId);
        Dues.Late late = settings.late(sheetId, today);
        Rate candidate = new Rate(sheetId, grade, pct.setScale(2), null, null);
        Map<Long, Person> byId = new LinkedHashMap<>();
        for (Person p : people.list(sheetId)) {
            byId.put(p.id(), p);
        }
        int count = 0;
        BigDecimal diff = BigDecimal.ZERO.setScale(2);
        for (Claim c : sheetClaims) {
            Person p = byId.get(c.personId());
            if (p == null || !c.status().isOpen() || Dues.bound(c) || c.date() == null
                    || !grade.equals(p.gradeOn(c.date()))) {
                continue;
            }
            BigDecimal now = Dues.due(c, rateOn(book.rates(c.id()), grade, c.date()), floor, late);
            BigDecimal then = Dues.due(c, candidate, floor, late);
            if (!same(now, then)) {
                count++;
                diff = diff.add(then == null ? BigDecimal.ZERO : then).subtract(now == null ? BigDecimal.ZERO : now);
            }
        }
        return new Preview(count, diff.setScale(2));
    }

    /** A claim's date and its due when it counts in live totals (null: it does not count, or has no due). */
    public record ClaimDue(LocalDate date, BigDecimal due) {
    }

    /** Every claim of the sheet with its due as the screen shows it, when it counts in live totals. */
    public List<ClaimDue> claimDues(String sheetId) {
        LocalDate today = sheets.find(sheetId).map(Sheet::today).orElse(null);
        RateRepository.RateBook book = rates.book(sheetId);
        var floor = settings.floor(sheetId);
        Dues.Late late = settings.late(sheetId, today);
        Map<Long, Person> byId = new LinkedHashMap<>();
        for (Person p : people.list(sheetId)) {
            byId.put(p.id(), p);
        }
        List<ClaimDue> out = new ArrayList<>();
        for (Claim c : claims.list(sheetId)) {
            Person p = byId.get(c.personId());
            BigDecimal due = null;
            if (p != null && Dues.countsLive(c, p.leftOutLive(today))) {
                due = Dues.due(c, rateOn(book.rates(c.id()), p.gradeOn(c.date()), c.date()), floor, late);
            }
            out.add(new ClaimDue(c.date(), due));
        }
        return out;
    }

    /** Write the ROLLUP and TOTALS lines for whatever moved since {@code before}. */
    public void record(String sheetId, String user, Snapshot before) {
        Snapshot after = snapshot(sheetId);
        String prefix = " sheet=" + sheetId + " by=" + user;
        for (Map.Entry<Long, Figures> e : after.people().entrySet()) {
            Figures now = e.getValue();
            Figures was = before.people().get(e.getKey());
            if (was == null || !same(was.claimed(), now.claimed()) || !same(was.due(), now.due())
                    || !same(was.overdue(), now.overdue())) {
                audit.record("ROLLUP" + prefix + " person=" + now.name() + " claimed=" + format(now.claimed())
                        + " due-total=" + format(now.due()) + " overdue-total=" + format(now.overdue()));
            }
        }
        if (!same(before.claimedTotal(), after.claimedTotal()) || !same(before.dueTotal(), after.dueTotal())
                || !same(before.overdueTotal(), after.overdueTotal())) {
            audit.record("TOTALS" + prefix + " claimed-total=" + format(after.claimedTotal())
                    + " due-total=" + format(after.dueTotal()) + " overdue-total=" + format(after.overdueTotal()));
        }
        recordAlerts(sheetId, prefix, before, after);
    }

    /**
     * Write one ALERT line, in list order, for each person whose due-total went from at or below the sheet's alert
     * threshold (or no due-total) to above it; nothing while the threshold is off.
     */
    private void recordAlerts(String sheetId, String prefix, Snapshot before, Snapshot after) {
        BigDecimal threshold = settings.alertThreshold(sheetId).orElse(null);
        if (threshold == null) {
            return;
        }
        for (Map.Entry<Long, Figures> e : after.people().entrySet()) {
            Figures now = e.getValue();
            Figures was = before.people().get(e.getKey());
            boolean wasAbove = was != null && was.due() != null && was.due().compareTo(threshold) > 0;
            if (!wasAbove && now.due() != null && now.due().compareTo(threshold) > 0) {
                audit.record("ALERT" + prefix + " name=" + now.name() + " due-total=" + format(now.due()));
            }
        }
    }

    /** Write a ROLLUP line for every person, in list order, and the TOTALS line, as the figures stand now. */
    public void recordAll(String sheetId, String user) {
        Snapshot now = snapshot(sheetId);
        String prefix = " sheet=" + sheetId + " by=" + user;
        for (Figures f : now.people().values()) {
            audit.record("ROLLUP" + prefix + " person=" + f.name() + " claimed=" + format(f.claimed())
                    + " due-total=" + format(f.due()) + " overdue-total=" + format(f.overdue()));
        }
        audit.record("TOTALS" + prefix + " claimed-total=" + format(now.claimedTotal())
                + " due-total=" + format(now.dueTotal()) + " overdue-total=" + format(now.overdueTotal()));
        recordAlerts(sheetId, prefix, new Snapshot(Map.of()), now);
    }

    /** Write one SNAPSHOT line per person, in list order, with their due-total as it stands in {@code figures}, and store it on the person with the day being left. */
    public void recordSnapshot(String sheetId, String user, Snapshot figures) {
        String prefix = " sheet=" + sheetId + " by=" + user;
        LocalDate day = sheets.find(sheetId).map(Sheet::today).orElse(null);
        for (Map.Entry<Long, Figures> e : figures.people().entrySet()) {
            Figures f = e.getValue();
            audit.record("SNAPSHOT" + prefix + " name=" + f.name() + " due-total=" + format(f.due()));
            if (day != null) {
                people.addSnapshot(e.getKey(), day, f.due()); // the line shown on the person: the day being left and the due-total
            }
        }
    }

    /**
     * Each person's score as the store holds it now, people in list order: the due of their SETTLED claims that count
     * and correct nothing (corrections left out),
     * divided by 100, minus 5 for every overdue claim of theirs that counts, rounded half to even to a whole number
     * (as the screen shows it).
     */
    public Map<Long, Map.Entry<String, java.math.BigInteger>> scores(String sheetId) {
        LocalDate today = sheets.find(sheetId).map(Sheet::today).orElse(null);
        RateRepository.RateBook book = rates.book(sheetId);
        List<Claim> sheetClaims = claims.list(sheetId);
        var floor = settings.floor(sheetId);
        Dues.Late late = settings.late(sheetId, today);
        Map<Long, Map.Entry<String, java.math.BigInteger>> out = new LinkedHashMap<>();
        for (Person p : people.list(sheetId)) {
            var leftOut = p.leftOutLive(today);
            BigDecimal settled = BigDecimal.ZERO;
            int overdueCount = 0;
            for (Claim c : sheetClaims) {
                if (c.personId() != p.id() || !Dues.countsLive(c, leftOut)) {
                    continue;
                }
                if (c.status() == net.officefloor.hq.app.claim.ClaimStatus.SETTLED
                        && (c.corrects() == null || c.corrects().isBlank())) { // corrections are left out of the score
                    BigDecimal d = Dues.due(c, rateOn(book.rates(c.id()), p.gradeOn(c.date()), c.date()), floor, late);
                    if (d != null) {
                        settled = settled.add(d);
                    }
                }
                if (Dues.overdue(c, late)) {
                    overdueCount++;
                }
            }
            BigDecimal score = settled.divide(BigDecimal.valueOf(100))
                    .subtract(BigDecimal.valueOf(5L * overdueCount))
                    .setScale(0, java.math.RoundingMode.HALF_EVEN);
            out.put(p.id(), Map.entry(p.name(), score.toBigIntegerExact()));
        }
        return out;
    }

    /** While the sheet's score log is on, write one SCORE line per person, in list order, with their score as it stands now. */
    public void recordScores(String sheetId, String user) {
        if (!settings.scoreLog(sheetId)) {
            return;
        }
        String prefix = " sheet=" + sheetId + " by=" + user;
        for (Map.Entry<String, java.math.BigInteger> s : scores(sheetId).values()) {
            audit.record("SCORE" + prefix + " name=" + s.getKey() + " score=" + s.getValue());
        }
    }

    private static boolean same(BigDecimal a, BigDecimal b) {
        return a == null ? b == null : b != null && a.compareTo(b) == 0;
    }

    private static String format(BigDecimal v) {
        return v == null ? "n/a" : v.setScale(2).toPlainString();
    }

    /** The grade's rate in force on a date: the latest from-date on or before it (none when every rate starts later, or that rate ended before it). */
    private static Rate rateOn(List<Rate> sheetRates, String grade, LocalDate date) {
        if (date == null) {
            return null;
        }
        Optional<Rate> rate = sheetRates.stream()
                .filter(r -> r.grade().equals(grade) && (r.from() == null || !r.from().isAfter(date)))
                .max(Comparator.comparing(Rate::from, Comparator.nullsFirst(Comparator.naturalOrder())));
        return rate.filter(r -> r.appliesThrough(date)).orElse(null);
    }
}
