package net.officefloor.hq.app.statement;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.claim.Claim;
import net.officefloor.hq.app.claim.ClaimStore;
import net.officefloor.hq.app.period.Period;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonStore;
import net.officefloor.hq.app.pool.Pool;
import net.officefloor.hq.app.pool.PoolMember;
import net.officefloor.hq.app.pool.PoolStore;
import net.officefloor.hq.app.rate.RateChain;
import net.officefloor.hq.app.rate.RateStore;
import net.officefloor.hq.app.settings.DatedSettings;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.sheet.SheetStore;
import org.springframework.stereotype.Service;

/**
 * The sheet's figures as the screen shows them: each person's claimed and due-total, and the
 * sheet's claimed-total and due-total (trimmed: see {@link #trimmedSum}). A change takes a {@link #snapshot} before it alters
 * anything and calls {@link #audit} after its own audit lines: one ROLLUP line per person whose
 * figures moved (in the order they were added; a new person counts as moved), then a TOTALS line
 * when the sheet's totals moved, then an ALERT line per person (in list order) whose due-total went
 * from at or below the alert threshold (or none) to above it. A person's overdue-total is the due (with late charge) of their
 * counting OPEN or PENDING claims past their due-by on the sheet's today.
 */
@Service
public class Rollup {

    /** One person's figures: claimed (two decimals) and due-total (two decimals or n/a); and in cents
     *  their settled-total and open-total (their due before the cap split by status: SETTLED, and OPEN
     *  or PENDING) and cut total. */
    public record Figures(String name, String claimed, String dueTotal, String overdueTotal, long settled, long open,
            long cut) {
    }

    /** The sheet's figures at one moment: per person id (in the order added), and the totals. */
    public record Snapshot(Map<Long, Figures> people, String claimedTotal, String dueTotal, String overdueTotal) {
    }

    private final SheetStore sheets;
    private final PersonStore people;
    private final ClaimStore claims;
    private final RateStore rates;
    private final Audit audit;
    private final SettingsStore settings;
    private final PoolStore pools;

    public Rollup(SheetStore sheets, PersonStore people, ClaimStore claims, RateStore rates, Audit audit,
            SettingsStore settings, PoolStore pools) {
        this.settings = settings;
        this.pools = pools;
        this.sheets = sheets;
        this.people = people;
        this.claims = claims;
        this.rates = rates;
        this.audit = audit;
    }

    /** The sheet's figures as they stand now. */
    public Snapshot snapshot(String sheetId) {
        return snapshot(people.list(sheetId), claims.list(sheetId), rates.chain(sheetId), settings.dated(sheetId),
                settings.policyDate(sheetId), sheets.today(sheetId), cutTotals(sheetId));
    }

    /** The sheet's figures as a screen viewing it as of {@code date} shows them: the sheet as it stood
     *  at the end of that day (see {@link SheetHistory#view}), with that date as its today, its
     *  ancestors' rates as they stood then too. */
    public Snapshot snapshotAsOf(String sheetId, LocalDate date, SheetHistory history) {
        SheetHistory.State then = history.view(sheetId, date);
        RateChain chain = rates.chain(sheetId, then.rates(), ancestor -> history.view(ancestor, date).rates());
        return snapshot(then.people(), then.claims(), chain, then.dated(), then.policyDate(date), date,
                cutTotalsAsOf(then, date));
    }

    /** Each person's cut total in cents now. */
    public Map<Long, Long> cutTotals(String sheetId) {
        return cutTotals(pools.list(sheetId));
    }

    /** Each person's cut total in cents as the sheet stood in {@code then} (see {@link SheetHistory#view}),
     *  with {@code date} as its today. */
    public static Map<Long, Long> cutTotalsAsOf(SheetHistory.State then, LocalDate date) {
        PoolStore.PoolData data = then.pools() == null ? PoolStore.PoolData.empty() : then.pools();
        String day = date.toString();
        java.util.Set<Long> held = new java.util.HashSet<>();
        for (Person p : then.people()) if (p.heldOn(day)) held.add(p.id());
        String pot = then.settings() == null ? null : then.settings().pot();
        java.math.BigDecimal sheetPot = pot == null || pot.isBlank() ? null : new java.math.BigDecimal(pot).setScale(2);
        return cutTotals(PoolStore.compute(data, date, sheetPot, held));
    }

    /** Each person's cut total in cents: their cuts across every pool they are a direct member of (a
     *  pool showing no cut adds nothing). */
    static Map<Long, Long> cutTotals(List<Pool> list) {
        Map<Long, Long> out = new HashMap<>();
        for (Pool pool : list)
            for (PoolMember m : pool.members()) {
                if (m.pool() != null || m.cut() == null || m.cut().isBlank()) continue;
                out.merge(m.personId(), Dues.cents(m.cut()), Long::sum);
            }
        return out;
    }

    /** How many of the sheet's claims are overdue and count (as the dashboard counts them), now. */
    public int overdueCount(String sheetId) {
        return overdueCount(people.list(sheetId), claims.list(sheetId), settings.dated(sheetId), sheets.today(sheetId));
    }

    /** How many of the sheet's claims were overdue and counted at the end of {@code date}, with that date as today. */
    public int overdueCountAsOf(String sheetId, LocalDate date, SheetHistory history) {
        SheetHistory.State then = history.view(sheetId, date);
        return overdueCount(then.people(), then.claims(), then.dated(), date);
    }

    private static int overdueCount(List<Person> peopleList, List<Claim> claimList, DatedSettings dated,
            LocalDate today) {
        Map<Long, Person> byId = new HashMap<>();
        for (Person p : peopleList) byId.put(p.id(), p);
        int n = 0;
        for (Claim c : claimList) {
            Person p = byId.get(c.personId());
            if (p == null || !counts(c, p, today)) continue;
            if (overdue(c, p.gradeOn(c.date()), dated, today)) n++;
        }
        return n;
    }

    /** The figures of the given people and claims, going by the rates, dated settings and policy date
     *  given, on {@code today}. */
    private static Snapshot snapshot(List<Person> peopleList, List<Claim> claimList, RateChain rateList,
            DatedSettings dated, LocalDate policy, LocalDate today, Map<Long, Long> cuts) {
        Map<Long, List<Claim>> byPerson = new HashMap<>();
        for (Claim c : claimList) byPerson.computeIfAbsent(c.personId(), k -> new ArrayList<>()).add(c);
        // the parts of shared claims their holders hold: each holder's due counts their part, the
        // claim's own person's the rest
        Map<Long, Person> byId = new HashMap<>();
        for (Person p : peopleList) byId.put(p.id(), p);
        Map<Long, Long> parts = new HashMap<>();
        Map<Long, Long> settledParts = new HashMap<>();
        for (Person p : peopleList)
            for (Claim c : byPerson.getOrDefault(p.id(), List.of())) {
                if (c.shares() == null || c.shares().isEmpty() || !counts(c, p, today)) continue;
                for (var s : c.shares()) {
                    Long part = part(c, s, byId.get(s.personId()), rateList, dated, policy);
                    if (part != null) parts.merge(s.personId(), part, Long::sum);
                    if (part != null && "SETTLED".equals(c.status())) settledParts.merge(s.personId(), part, Long::sum);
                }
            }
        Map<Long, Figures> out = new LinkedHashMap<>();
        long claimedTotal = 0;
        List<Long> dueFigures = new ArrayList<>();
        List<Long> overdueFigures = new ArrayList<>();
        for (Person p : peopleList) {
            long claimed = 0;
            long due = 0;
            boolean figured = false;
            long overdue = 0;
            long settled = 0;
            long open = 0;
            String latest = null;
            for (Claim c : byPerson.getOrDefault(p.id(), List.of())) {
                // a hold takes a claim out of no total (only out of pool cuts)
                // claimed leaves out corrections; their due still counts
                if (c.corrects() == null && countsClaimed(c, p, today)) claimed += Dues.cents(c.amount());
                if (!counts(c, p, today)) continue;
                latest = later(latest, c.date());
                Long cents = Dues.total(c, p.gradeOn(c.date()), rateList, dated, today, policy);
                if (cents != null && overdue(c, p.gradeOn(c.date()), dated, today)) overdue += cents;
                if (cents == null) continue;
                long own = ownPart(c, cents, byId::get, rateList, dated, policy);
                due += own;
                if ("SETTLED".equals(c.status())) settled += own;
                else open += own;
                // a claim with a figure (its grade on its date had a rate, or it is fixed) shows the total
                figured = true;
            }
            Long held = parts.get(p.id());
            if (held != null) {
                long heldSettled = settledParts.getOrDefault(p.id(), 0L);
                settled += heldSettled;
                open += held - heldSettled;
                due += held;
                figured = true;
            }
            boolean rated = today != null && Dues.rateOn(rateList, p.grade(), today.toString()) != null;
            claimedTotal += claimed;
            overdueFigures.add(overdue);
            String shownDue = "n/a";
            if (rated || figured) {
                due = capped(due, capOn(dated, latest), cuts.getOrDefault(p.id(), 0L));
                dueFigures.add(due);
                shownDue = TakeStatement.money(due);
            }
            out.put(p.id(), new Figures(p.name(), TakeStatement.money(claimed), shownDue,
                    TakeStatement.money(overdue), settled, open, cuts.getOrDefault(p.id(), 0L)));
        }
        return new Snapshot(out, TakeStatement.money(claimedTotal),
                TakeStatement.money(trimmedSum(dueFigures)), TakeStatement.money(trimmedSum(overdueFigures)));
    }

    /** An amount in cents as money (two decimals). */
    public static String money(long cents) {
        return TakeStatement.money(cents);
    }

    /** The part of a claim's due (in cents) its own person holds: the due less its holders' parts
     *  (see {@link #part}; {@code holders} finds a holder by id). */
    public static long ownPart(Claim c, long cents, java.util.function.LongFunction<Person> holders, RateChain rates,
            DatedSettings dated, LocalDate policy) {
        long own = cents;
        if (c.shares() != null)
            for (var s : c.shares()) {
                Long part = part(c, s, holders.apply(s.personId()), rates, dated, policy);
                if (part != null) own -= part;
            }
        return own;
    }

    /** A holder's part of a shared claim in cents (see {@link Dues#sharePart}): their grade on the claim's date
     *  goes by; null when that grade has no rate (or the holder is not on the sheet) and the claim is not settled. */
    static Long part(Claim c, net.officefloor.hq.app.claim.ClaimShare s, Person holder, RateChain rates,
            DatedSettings dated, LocalDate policy) {
        String grade = holder == null ? null : holder.gradeOn(c.date());
        if (grade == null && !Dues.settled(c)) return null;
        return Dues.sharePart(c, s, grade, rates, dated, policy);
    }

    /** Each person's score as the screen shows it now, by name in list order (the order added): the due of
     *  their SETTLED claims that count and correct nothing divided by 100, minus 5 for every overdue claim that counts, rounded
     *  half to even to a whole number. */
    public Map<Long, String[]> scores(String sheetId) {
        RateChain rateList = rates.chain(sheetId);
        DatedSettings dated = settings.dated(sheetId);
        LocalDate policy = settings.policyDate(sheetId);
        LocalDate today = sheets.today(sheetId);
        Map<Long, List<Claim>> byPerson = new HashMap<>();
        for (Claim c : claims.list(sheetId)) byPerson.computeIfAbsent(c.personId(), k -> new ArrayList<>()).add(c);
        Map<Long, String[]> out = new LinkedHashMap<>();
        for (Person p : people.list(sheetId)) {
            long settled = 0;
            long overdueCount = 0;
            for (Claim c : byPerson.getOrDefault(p.id(), List.of())) {
                if (!counts(c, p, today)) continue;
                String grade = p.gradeOn(c.date());
                if ("SETTLED".equals(c.status()) && c.corrects() == null) {
                    Long cents = Dues.total(c, grade, rateList, dated, today, policy);
                    if (cents != null) settled += cents;
                }
                if (overdue(c, grade, dated, today)) overdueCount++;
            }
            long n = settled - 50000L * overdueCount;
            long q = Math.floorDiv(n, 10000L);
            long r = n - q * 10000L;
            if (r > 5000 || (r == 5000 && q % 2 != 0)) q++;
            out.put(p.id(), new String[] { p.name(), Long.toString(q) });
        }
        return out;
    }

    /** A sheet total of per-person figures: their sum, leaving out the single highest and the
     *  single lowest figure when there are three or more. */
    static long trimmedSum(List<Long> figures) {
        long sum = 0;
        for (long v : figures) sum += v;
        if (figures.size() < 3) return sum;
        return sum - java.util.Collections.max(figures) - java.util.Collections.min(figures);
    }

    /** True when the claim is OPEN or PENDING, not deferred, and its due-by plus its grade's grace (see
     *  {@link Dues#lateFrom}) is before the sheet's today. */
    static boolean overdue(Claim c, String grade, DatedSettings dated, LocalDate today) {
        if (today == null || c.dueBy() == null) return false;
        if (!"OPEN".equals(c.status()) && !"PENDING".equals(c.status())) return false;
        if (c.deferredOn(today)) return false;
        return Dues.lateFrom(c, grade, dated).isBefore(today);
    }

    /** The later of two dates (yyyy-mm-dd); either may be null. */
    public static String later(String a, String b) {
        if (a == null) return b;
        if (b == null) return a;
        return a.compareTo(b) >= 0 ? a : b;
    }

    /** A person's cap in cents: the one in force on the date of their latest claim that counts
     *  ({@code latest}, yyyy-mm-dd); null when there is none (or no claim counts). */
    public static Long capOn(DatedSettings dated, String latest) {
        return latest == null ? null : dated.capOn(LocalDate.parse(latest));
    }

    /** A due-total held to the cap less the person's cut total (in cents; null for no cap), not below 0. */
    static long capped(long due, Long cap, long cut) {
        if (cap == null) return due;
        long room = Math.max(0, cap - cut);
        return due > room ? room : due;
    }

    /** The due-total of the claims that counted at the end of {@code to} (by their status log; OPEN, PENDING and SETTLED, but not OPEN ones held on their date) with a due-by from {@code from} to {@code to}
     *  (yyyy-mm-dd, inclusive), in cents; a claim with no figure adds nothing. */
    public long dueCentsBetween(String sheetId, String from, String to) {
        long total = 0;
        for (long cents : dueCentsByPersonBetween(sheetId, from, to).values()) total += cents;
        return total;
    }

    /** Each person's due-total (as {@link #dueCentsBetween}) for claims with a due-by from {@code from} to
     *  {@code to}, in cents, for every person on the sheet (0 with none), in the order added. */
    public Map<Long, Long> dueCentsByPersonBetween(String sheetId, String from, String to) {
        RateChain rateList = rates.chain(sheetId);
        DatedSettings dated = settings.dated(sheetId);
        LocalDate today = sheets.today(sheetId);
        LocalDate policy = settings.policyDate(sheetId);
        Map<Long, Person> grades = new HashMap<>();
        Map<Long, Long> out = new LinkedHashMap<>();
        for (Person p : people.list(sheetId)) {
            grades.put(p.id(), p);
            out.put(p.id(), 0L);
        }
        for (Claim c : claims.list(sheetId)) {
            Person p = grades.get(c.personId());
            if (p == null) continue;
            // a claim belongs to the period containing its due-by
            if (c.dueBy().compareTo(from) < 0 || c.dueBy().compareTo(to) > 0) continue;
            // counted by the status it had at the end of the period's last day; its figure as shown now;
            // the live rules for deferred and held claims leave out only a claim OPEN or PENDING now
            String asOf = c.statusAsOf(to);
            if (!"OPEN".equals(asOf) && !"PENDING".equals(asOf) && !"SETTLED".equals(asOf)) continue;
            if (c.deferredOn(today)) continue;
            boolean openNow = "OPEN".equals(c.status()) || "PENDING".equals(c.status());
            if (openNow && !counts(c, p, today)) continue;
            Long cents = Dues.total(c, p.gradeOn(c.date()), rateList, dated, today, policy);
            if (cents != null) out.merge(p.id(), cents, Long::sum);
        }
        return out;
    }

    /** Each person's open figure at the end of {@code end} (yyyy-mm-dd) in cents, for every person on
     *  the sheet (0 with none), in the order added: the due figures (as shown now) of the person's
     *  claims that count, belong to one of {@code periods} (the one containing their due-by), and were
     *  OPEN or PENDING (by their status log) at the end of {@code end}. */
    public Map<Long, Long> openCentsByPersonAt(String sheetId, List<Period> periods, String end) {
        RateChain rateList = rates.chain(sheetId);
        DatedSettings dated = settings.dated(sheetId);
        LocalDate today = sheets.today(sheetId);
        LocalDate policy = settings.policyDate(sheetId);
        Map<Long, Person> byId = new HashMap<>();
        Map<Long, Long> out = new LinkedHashMap<>();
        for (Person p : people.list(sheetId)) {
            byId.put(p.id(), p);
            out.put(p.id(), 0L);
        }
        for (Claim c : claims.list(sheetId)) {
            Person p = byId.get(c.personId());
            if (p == null || c.dueBy() == null) continue;
            boolean home = false;
            for (Period x : periods)
                if (x.from().compareTo(c.dueBy()) <= 0 && x.to().compareTo(c.dueBy()) >= 0) home = true;
            if (!home) continue;
            String asOf = c.statusAsOf(end);
            if (!"OPEN".equals(asOf) && !"PENDING".equals(asOf)) continue;
            if (c.deferredOn(today)) continue;
            boolean openNow = "OPEN".equals(c.status()) || "PENDING".equals(c.status());
            if (openNow && !counts(c, p, today)) continue;
            Long cents = Dues.total(c, p.gradeOn(c.date()), rateList, dated, today, policy);
            if (cents != null) out.merge(p.id(), cents, Long::sum);
        }
        return out;
    }

    /** Each person's carried figure for {@code period} in cents, for every person on the sheet (0 with
     *  none), in the order added: the due figures (as shown now) of the person's claims that count,
     *  belong to one of {@code periods} (the one containing their due-by) ending before this one starts,
     *  and were OPEN or PENDING (by their status log) at the end of this period's last day, plus the
     *  person's opening balance for it. */
    public Map<Long, Long> carriedCentsByPerson(String sheetId, List<Period> periods, Period period) {
        RateChain rateList = rates.chain(sheetId);
        DatedSettings dated = settings.dated(sheetId);
        LocalDate today = sheets.today(sheetId);
        LocalDate policy = settings.policyDate(sheetId);
        Map<Long, Person> byId = new HashMap<>();
        Map<Long, Long> out = new LinkedHashMap<>();
        for (Person p : people.list(sheetId)) {
            byId.put(p.id(), p);
            out.put(p.id(), 0L);
        }
        for (Claim c : claims.list(sheetId)) {
            Person p = byId.get(c.personId());
            if (p == null || c.dueBy() == null) continue;
            Period home = null;
            for (Period x : periods)
                if (x.from().compareTo(c.dueBy()) <= 0 && x.to().compareTo(c.dueBy()) >= 0) home = x;
            if (home == null || home.to().compareTo(period.from()) >= 0) continue;
            String asOf = c.statusAsOf(period.to());
            if (!"OPEN".equals(asOf) && !"PENDING".equals(asOf)) continue;
            if (c.deferredOn(today)) continue;
            boolean openNow = "OPEN".equals(c.status()) || "PENDING".equals(c.status());
            if (openNow && !counts(c, p, today)) continue;
            Long cents = Dues.total(c, p.gradeOn(c.date()), rateList, dated, today, policy);
            if (cents != null) out.merge(p.id(), cents, Long::sum);
        }
        // each person's opening balance for the period adds to their carried figure
        if (period.openings() != null)
            for (Map.Entry<Long, String> e : period.openings().entrySet())
                if (out.containsKey(e.getKey()))
                    out.merge(e.getKey(), new java.math.BigDecimal(e.getValue()).movePointRight(2).longValueExact(), Long::sum);
        return out;
    }

    /** The due in cents settling the claim now would freeze: its floored figure (the greater of the floor
     *  in force on its date and its figure) plus the late charge on the sheet's today worked out on that
     *  floored figure (a claim a statement bound whole, the figure it is bound to); a correction's figure alone; null when no figure applies. */
    public Long settleCents(String sheetId, Claim c) {
        Person p = people.find(sheetId, c.personId());
        if (p == null) return null;
        return Dues.total(c, p.gradeOn(c.date()), rates.chain(sheetId), settings.dated(sheetId),
                sheets.today(sheetId), settings.policyDate(sheetId));
    }

    /** A claim's due (in cents; null for n/a) as the as-of view works it out. */
    public record AsOfDue(Long cents) {
    }

    /** The due settling the claim as of {@code date} would freeze: its figure as the as-of view of that day works it
     *  out (the sheet as it stood at the end of that day, with that date as its today); null when the claim (or its
     *  person) did not exist then. */
    public AsOfDue settleCentsAsOf(String sheetId, long claimId, LocalDate date, SheetHistory history) {
        SheetHistory.State then = history.view(sheetId, date);
        Claim c = null;
        for (Claim x : then.claims()) if (x.id() == claimId) c = x;
        if (c == null || "DELETED".equals(c.status())) return null;
        Person p = then.person(c.personId());
        if (p == null) return null;
        RateChain chain = rates.chain(sheetId, then.rates(), ancestor -> history.view(ancestor, date).rates());
        return new AsOfDue(Dues.total(c, p.gradeOn(c.date()), chain, then.dated(), date, then.policyDate(date)));
    }

    /** The claim's due as the screen shows it now, with any late charge (two decimals), or n/a. */
    public String dueText(String sheetId, Claim c) {
        Person p = people.find(sheetId, c.personId());
        if (p == null) return "n/a";
        Long cents = Dues.total(c, p.gradeOn(c.date()), rates.chain(sheetId), settings.dated(sheetId),
                sheets.today(sheetId), settings.policyDate(sheetId));
        return cents == null ? "n/a" : TakeStatement.money(cents);
    }

    /** True when the claim counts in live totals: OPEN, PENDING or SETTLED, but not an OPEN one
     *  deferred past the sheet's {@code today}, nor an OPEN or PENDING one of a person retired on or before
     *  {@code today}, unless a statement binds it. A hold (the claim's own or its person's) takes it out of no
     *  total; holds only matter to pool cuts. */
    static boolean counts(Claim c, Person p, LocalDate today) {
        if (c.deferredOn(today)) return false;
        if ("SETTLED".equals(c.status())) return true;
        if (!"OPEN".equals(c.status()) && !"PENDING".equals(c.status())) return false;
        boolean bound = Dues.bound(c);
        if (bound) return true;
        if (p == null) return true;
        return !p.retiredOn(today);
    }

    /** True when the claim counts toward claimed and the claimed-total: as {@link #counts}, but a hold
     *  (the claim's own or its person's) does not take it out. */
    static boolean countsClaimed(Claim c, Person p, LocalDate today) {
        if (c.deferredOn(today)) return false;
        if ("SETTLED".equals(c.status())) return true;
        if (!"OPEN".equals(c.status()) && !"PENDING".equals(c.status())) return false;
        if (Dues.bound(c)) return true;
        return p == null || !p.retiredOn(today);
    }

    /** Record the figures that moved since {@code before}; nothing when none did. */
    public void audit(String sheetId, String user, Snapshot before) {
        Snapshot after = snapshot(sheetId);
        for (Map.Entry<Long, Figures> e : after.people().entrySet()) {
            Figures now = e.getValue();
            Figures was = before.people().get(e.getKey());
            if (was != null && was.claimed().equals(now.claimed()) && was.dueTotal().equals(now.dueTotal())
                    && was.overdueTotal().equals(now.overdueTotal()))
                continue;
            audit.change("ROLLUP", sheetId, user, "person=" + now.name(), "claimed=" + now.claimed(),
                    "due-total=" + now.dueTotal(), "overdue-total=" + now.overdueTotal());
        }
        if (!Objects.equals(before.claimedTotal(), after.claimedTotal())
                || !Objects.equals(before.dueTotal(), after.dueTotal())
                || !Objects.equals(before.overdueTotal(), after.overdueTotal()))
            audit.change("TOTALS", sheetId, user, "claimed-total=" + after.claimedTotal(),
                    "due-total=" + after.dueTotal(), "overdue-total=" + after.overdueTotal());
        Long threshold = settings.alertThreshold(sheetId);
        if (threshold == null) return;
        for (Map.Entry<Long, Figures> e : after.people().entrySet()) {
            Figures now = e.getValue();
            Figures was = before.people().get(e.getKey());
            if (!above(now.dueTotal(), threshold)) continue;
            if (was != null && above(was.dueTotal(), threshold)) continue;
            audit.change("ALERT", sheetId, user, "name=" + now.name(), "due-total=" + now.dueTotal());
        }
    }

    /** True when the due-total shown (two decimals, or n/a for none) is above the threshold in cents. */
    private static boolean above(String dueTotal, long threshold) {
        if (dueTotal == null || "n/a".equals(dueTotal)) return false;
        return Dues.cents(dueTotal) > threshold;
    }
}
