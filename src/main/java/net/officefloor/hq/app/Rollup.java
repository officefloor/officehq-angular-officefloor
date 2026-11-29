package net.officefloor.hq.app;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.claim.ClaimResponse;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.person.PersonResponse;
import net.officefloor.hq.app.pool.PoolRepository;
import net.officefloor.hq.app.pool.PoolResponse;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.rate.RateResponse;
import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import org.springframework.stereotype.Service;

/**
 * The sheet's figures as the screen shows them: each person's claimed and due-total, and the sheet's
 * claimed-total and due-total. A change takes a {@link #snapshot} before it writes, and after its own
 * audit lines calls {@link #report} to audit the figures it moved (ROLLUP per person, then TOTALS, then an ALERT per person whose
 * due-total crossed above the alert threshold).
 */
@Service
public class Rollup {
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);
    private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2);

    /**
     * A person's figures; due null when n/a; overdue the sum of the figures of their overdue claims;
     * settled the figures of their SETTLED claims that count and correct nothing (for the score); overdueCount how many of their claims that
     * count are overdue; settledTotal the figures of their SETTLED claims that count (corrections included) and
     * openTotal those of their other claims that count (the due-total before the cap, split in two); cutTotal
     * their cut total (0.00 when none).
     */
    public record Figures(String name, BigDecimal claimed, BigDecimal due, BigDecimal overdue, BigDecimal settled,
            int overdueCount, BigDecimal settledTotal, BigDecimal openTotal, BigDecimal cutTotal) {
        /** The score: settled / 100, minus 5 per overdue claim, rounded half to even to a whole number. */
        public java.math.BigInteger score() {
            return settled.divide(HUNDRED).subtract(BigDecimal.valueOf(5L * overdueCount))
                    .setScale(0, RoundingMode.HALF_EVEN).toBigInteger();
        }

        boolean sameAs(Figures o) {
            return o != null && claimed.compareTo(o.claimed) == 0 && Objects.equals(due, o.due)
                    && overdue.compareTo(o.overdue) == 0;
        }
    }

    /** Everyone's figures (by person id, in list order) and the sheet's totals. */
    public record Snapshot(Map<Long, Figures> people, BigDecimal claimedTotal, BigDecimal dueTotal,
            BigDecimal overdueTotal) {
    }

    private final SheetRepository sheets;
    private final PersonRepository people;
    private final ClaimRepository claims;
    private final RateRepository rates;
    private final SettingRepository settings;
    private final PoolRepository pools;
    private final Audit audit;

    public Rollup(SheetRepository sheets, PersonRepository people, ClaimRepository claims, RateRepository rates,
            SettingRepository settings, PoolRepository pools, Audit audit) {
        this.settings = settings;
        this.pools = pools;
        this.sheets = sheets;
        this.people = people;
        this.claims = claims;
        this.rates = rates;
        this.audit = audit;
    }

    /** The sheet's figures now. */
    public Snapshot snapshot(String sheetId) {
        LocalDate today = sheets.today(sheetId);
        List<RateResponse> rateList = rates.effective(sheetId);
        List<ClaimResponse> claimList = claims.list(sheetId);
        SettingRepository.Dated floor = settings.floors(sheetId);
        SettingRepository.Dated caps = settings.caps(sheetId);
        Late late = late(sheetId);
        LocalDate policy = settings.policyDate(sheetId, today);
        SettingRepository.Dated modes = settings.roundings(sheetId);
        Map<String, String> dates = datesByNumber(claimList);
        Map<Long, Figures> figures = new LinkedHashMap<>();
        BigDecimal claimedTotal = ZERO;
        List<BigDecimal> dues = new java.util.ArrayList<>();
        List<BigDecimal> overdues = new java.util.ArrayList<>();
        List<PersonResponse> peopleList = people.list(sheetId);
        Map<Long, PersonResponse> byId = new LinkedHashMap<>();
        for (PersonResponse p : peopleList) byId.put(p.id(), p);
        Map<Long, BigDecimal> cutTotals = cutTotals(sheetId, peopleList, today);
        for (PersonResponse p : peopleList) {
            BigDecimal claimed = ZERO;
            BigDecimal due = ZERO;
            BigDecimal overdue = ZERO;
            BigDecimal settled = ZERO;
            BigDecimal settledAll = ZERO;
            int overdueCount = 0;
            boolean anyFigure = false;
            String latest = null;
            for (ClaimResponse c : claimList) {
                if (c.personId() != p.id()) {
                    // a share this person holds of another's claim: their part, at the rate of their own grade
                    String share = shareOf(c, p.id());
                    PersonResponse owner = share == null ? null : byId.get(c.personId());
                    if (owner == null || !counts(c, owner, today)) continue;
                    BigDecimal part;
                    if (c.settledDue() != null) {
                        // a settled claim keeps its parts as frozen
                        part = part(new BigDecimal(c.settledDue()), share);
                    } else {
                        String pct = rateAt(rateList, p.gradeOn(c.date()), c.date(), c.id());
                        if (pct == null) continue;
                        part = holderPart(c.amount(), share, new BigDecimal(pct),
                                rounding(roundDate(c, dates), policy, modes));
                    }
                    due = due.add(part);
                    if (c.status().equals("SETTLED")) settledAll = settledAll.add(part);
                    if (c.status().equals("SETTLED") && !c.isCorrection()) settled = settled.add(part);
                    anyFigure = true;
                    continue;
                }
                // a correction counts toward due but not toward claimed
                if (countsClaimed(c, p, today) && !c.isCorrection()) claimed = claimed.add(new BigDecimal(c.amount()));
                if (!counts(c, p, today)) continue;
                if (latest == null || c.date().compareTo(latest) > 0) latest = c.date();
                if (isOverdue(c, late)) overdueCount++;
                BigDecimal d = claimDue(c, rateAt(rateList, p.gradeOn(c.date()), c.date(), c.id()), floor, late,
                        rounding(roundDate(c, dates), policy, modes));
                if (d != null) {
                    // the claim's own person keeps its due less the parts of its share holders
                    RoundingMode mode = rounding(roundDate(c, dates), policy, modes);
                    BigDecimal own = ownPart(c, d, h -> {
                        PersonResponse holder = byId.get(h);
                        String r = holder == null ? null : rateAt(rateList, holder.gradeOn(c.date()), c.date(), c.id());
                        return r == null ? null : new BigDecimal(r);
                    }, mode);
                    due = due.add(own);
                    if (c.status().equals("SETTLED")) settledAll = settledAll.add(own);
                    if (isOverdue(c, late)) overdue = overdue.add(d);
                    // a correction does not count toward the score
                    if (c.status().equals("SETTLED") && !c.isCorrection()) settled = settled.add(own);
                    // a claim with a figure (fixed, or live at the grade in force on its date) shows the total
                    anyFigure = true;
                }
            }
            String rateToday = today == null ? null : rateAt(rateList, p.gradeOn(today.toString()), today.toString());
            BigDecimal dueOrNa = rateToday == null && !anyFigure ? null
                    : capped(due, capOf(caps, latest, today), cutTotals.getOrDefault(p.id(), ZERO));
            figures.put(p.id(), new Figures(p.name(), claimed, dueOrNa, overdue, settled, overdueCount,
                    settledAll, due.subtract(settledAll), cutTotals.getOrDefault(p.id(), ZERO).setScale(2)));
            overdues.add(overdue);
            claimedTotal = claimedTotal.add(claimed);
            if (dueOrNa != null) dues.add(dueOrNa);
        }
        return new Snapshot(figures, claimedTotal, trimmedSum(dues), trimmedSum(overdues));
    }

    /** The share (percent) a person holds of a claim, or null when they hold none. */
    public static String shareOf(ClaimResponse c, long personId) {
        for (ClaimResponse.ClaimShare s : c.shares()) if (s.personId() == personId) return s.share();
        return null;
    }

    /** A share holder's frozen part of a settled claim: its settled due times their share divided by 100, rounded half to even. */
    public static BigDecimal part(BigDecimal due, String share) {
        return due.multiply(new BigDecimal(share)).divide(HUNDRED, 2, RoundingMode.HALF_EVEN);
    }

    /**
     * A share holder's part of an unsettled claim: its amount times their share divided by 100, times the
     * rate (percent) of the holder's own grade in force on the claim's date divided by 100, rounded like the
     * claim; 0.00 when their grade has no rate.
     */
    public static BigDecimal holderPart(String amount, String share, BigDecimal pct, RoundingMode mode) {
        if (pct == null) return ZERO;
        return new BigDecimal(amount).multiply(new BigDecimal(share)).multiply(pct)
                .divide(BigDecimal.valueOf(10000), 2, mode);
    }

    /**
     * The claim's own person's part of its due: the due less the parts of its share holders (a settled
     * claim's parts frozen as its settled due times the share; else each holder's part at their own grade's
     * rate, see {@link #holderPart}); {@code holderPct} gives a holder's rate on the claim's date (null: none).
     */
    public static BigDecimal ownPart(ClaimResponse c, BigDecimal due,
            java.util.function.Function<Long, BigDecimal> holderPct, RoundingMode mode) {
        BigDecimal own = due;
        for (ClaimResponse.ClaimShare s : c.shares()) {
            own = own.subtract(c.settledDue() != null ? part(new BigDecimal(c.settledDue()), s.share())
                    : holderPart(c.amount(), s.share(), holderPct.apply(s.personId()), mode));
        }
        return own;
    }

    /**
     * The due-total of the claims that count (SETTLED, or OPEN unless its person is retired and it is unbound) whose due-by falls in from..to (inclusive): each claim's
     * figure as the screen shows it; a claim with no figure adds nothing.
     */
    public BigDecimal periodDue(String sheetId, LocalDate from, LocalDate to) {
        BigDecimal total = ZERO;
        for (BigDecimal d : periodDueByPerson(sheetId, from, to).values()) total = total.add(d);
        return total.setScale(2);
    }

    /**
     * Each person's due-total for from..to (inclusive), by person id in list order: the figures of
     * their claims whose due-by falls in it that counted by their status at the end of its last day (see
     * {@link #countsAtEnd}), each as shown now (a claim with no figure adds nothing); 0.00 when none.
     */
    public Map<Long, BigDecimal> periodDueByPerson(String sheetId, LocalDate from, LocalDate to) {
        List<RateResponse> rateList = rates.effective(sheetId);
        SettingRepository.Dated floor = settings.floors(sheetId);
        LocalDate today = sheets.today(sheetId);
        Late late = late(sheetId);
        LocalDate policy = settings.policyDate(sheetId, today);
        SettingRepository.Dated modes = settings.roundings(sheetId);
        List<ClaimResponse> claimList = claims.list(sheetId);
        Map<String, String> dates = datesByNumber(claimList);
        Map<Long, PersonResponse> byId = new LinkedHashMap<>();
        for (PersonResponse p : people.list(sheetId)) byId.put(p.id(), p);
        String f = from.toString();
        String t = to.toString();
        Map<Long, BigDecimal> totals = new LinkedHashMap<>();
        for (Long pid : byId.keySet()) totals.put(pid, ZERO);
        for (ClaimResponse c : claimList) {
            PersonResponse p = byId.get(c.personId());
            String in = ClaimRepository.dueByOf(c).toString();
            if (p == null || in.compareTo(f) < 0 || in.compareTo(t) > 0) continue;
            if (!countsAtEnd(c, p, today, t)) continue;
            BigDecimal d = claimDue(c, rateAt(rateList, p.gradeOn(c.date()), c.date(), c.id()), floor, late,
                    rounding(roundDate(c, dates), policy, modes));
            if (d != null) totals.merge(p.id(), d, BigDecimal::add);
        }
        totals.replaceAll((k, v) -> v.setScale(2));
        return totals;
    }

    /**
     * Each person's carried figure for the period from..to (inclusive), by person id in list order: the
     * figures (as shown now) of their claims that count whose due-by falls in one of the {@code earlier}
     * periods (each a from..to pair ending before this one starts) and that were still OPEN or PENDING at
     * the end of this period's last day, by the status log; 0.00 when none.
     */
    public Map<Long, BigDecimal> carriedByPerson(String sheetId, LocalDate from, LocalDate to,
            List<LocalDate[]> periods) {
        List<RateResponse> rateList = rates.effective(sheetId);
        SettingRepository.Dated floor = settings.floors(sheetId);
        LocalDate today = sheets.today(sheetId);
        Late late = late(sheetId);
        LocalDate policy = settings.policyDate(sheetId, today);
        SettingRepository.Dated modes = settings.roundings(sheetId);
        List<ClaimResponse> claimList = claims.list(sheetId);
        Map<String, String> dates = datesByNumber(claimList);
        Map<Long, PersonResponse> byId = new LinkedHashMap<>();
        for (PersonResponse p : people.list(sheetId)) byId.put(p.id(), p);
        String t = to.toString();
        List<LocalDate[]> earlier = new java.util.ArrayList<>();
        for (LocalDate[] q : periods) if (q[1].isBefore(from)) earlier.add(q);
        Map<Long, BigDecimal> totals = new LinkedHashMap<>();
        for (Long pid : byId.keySet()) totals.put(pid, ZERO);
        for (ClaimResponse c : claimList) {
            PersonResponse p = byId.get(c.personId());
            if (p == null) continue;
            LocalDate due = ClaimRepository.dueByOf(c);
            boolean inEarlier = false;
            for (LocalDate[] q : earlier) if (!due.isBefore(q[0]) && !due.isAfter(q[1])) inEarlier = true;
            if (!inEarlier) continue;
            String status = statusAt(c, t);
            if (!"OPEN".equals(status) && !"PENDING".equals(status)) continue;
            if (!countsAtEnd(c, p, today, t)) continue;
            BigDecimal d = claimDue(c, rateAt(rateList, p.gradeOn(c.date()), c.date(), c.id()), floor, late,
                    rounding(roundDate(c, dates), policy, modes));
            if (d != null) totals.merge(p.id(), d, BigDecimal::add);
        }
        totals.replaceAll((k, v) -> v.setScale(2));
        return totals;
    }

    /**
     * A claim's due as the screen shows it now (two decimals), or "n/a" when it has no figure; null when
     * there is no such claim on the sheet.
     */
    public String dueText(String sheetId, long claimId) {
        List<ClaimResponse> claimList = claims.list(sheetId);
        ClaimResponse c = null;
        for (ClaimResponse x : claimList) if (x.id() == claimId) c = x;
        if (c == null) return null;
        PersonResponse p = null;
        for (PersonResponse x : people.list(sheetId)) if (x.id() == c.personId()) p = x;
        if (p == null) return null;
        LocalDate today = sheets.today(sheetId);
        Late late = late(sheetId);
        BigDecimal d = claimDue(c, rateAt(rates.effective(sheetId), p.gradeOn(c.date()), c.date(), c.id()), settings.floors(sheetId),
                late, rounding(roundDate(c, datesByNumber(claimList)), settings.policyDate(sheetId, today), settings.roundings(sheetId)));
        return d == null ? "n/a" : d.setScale(2).toPlainString();
    }

    /**
     * Each claim's due as the screen shows it now, by claim id, for the claims that count in the live
     * totals (see {@link #counts}); a claim with no figure (n/a) is left out.
     */
    public Map<Long, BigDecimal> countedDues(String sheetId) {
        List<ClaimResponse> claimList = claims.list(sheetId);
        Map<Long, PersonResponse> byId = new LinkedHashMap<>();
        for (PersonResponse p : people.list(sheetId)) byId.put(p.id(), p);
        LocalDate today = sheets.today(sheetId);
        List<RateResponse> rateList = rates.effective(sheetId);
        SettingRepository.Dated floor = settings.floors(sheetId);
        Late late = late(sheetId);
        LocalDate policy = settings.policyDate(sheetId, today);
        SettingRepository.Dated modes = settings.roundings(sheetId);
        Map<String, String> dates = datesByNumber(claimList);
        Map<Long, BigDecimal> out = new LinkedHashMap<>();
        for (ClaimResponse c : claimList) {
            PersonResponse p = byId.get(c.personId());
            if (p == null || !counts(c, p, today)) continue;
            BigDecimal d = claimDue(c, rateAt(rateList, p.gradeOn(c.date()), c.date(), c.id()), floor, late,
                    rounding(roundDate(c, dates), policy, modes));
            if (d != null) out.put(c.id(), d);
        }
        return out;
    }

    /** Audit the figures that moved since {@code before}: one ROLLUP per changed person, then TOTALS. */
    public void report(String sheetId, String by, Snapshot before) {
        Snapshot after = snapshot(sheetId);
        for (Map.Entry<Long, Figures> e : after.people().entrySet()) {
            Figures now = e.getValue();
            if (now.sameAs(before.people().get(e.getKey()))) continue;
            audit.record("ROLLUP sheet=" + sheetId + " by=" + by + " person=" + now.name()
                    + " claimed=" + now.claimed().toPlainString()
                    + " due-total=" + (now.due() == null ? "n/a" : now.due().toPlainString())
                    + " overdue-total=" + now.overdue().toPlainString());
        }
        if (after.claimedTotal().compareTo(before.claimedTotal()) != 0
                || after.dueTotal().compareTo(before.dueTotal()) != 0
                || after.overdueTotal().compareTo(before.overdueTotal()) != 0)
            audit.record("TOTALS sheet=" + sheetId + " by=" + by
                    + " claimed-total=" + after.claimedTotal().toPlainString()
                    + " due-total=" + after.dueTotal().toPlainString()
                    + " overdue-total=" + after.overdueTotal().toPlainString());
        BigDecimal threshold = settings.alertThreshold(sheetId);
        if (threshold == null) return;
        for (Map.Entry<Long, Figures> e : after.people().entrySet()) {
            Figures now = e.getValue();
            if (!above(now, threshold) || above(before.people().get(e.getKey()), threshold)) continue;
            audit.record("ALERT sheet=" + sheetId + " by=" + by + " name=" + now.name()
                    + " due-total=" + now.due().toPlainString());
        }
    }

    /** Whether a person's due-total is above the threshold (n/a, or no figures, is not). */
    private static boolean above(Figures f, BigDecimal threshold) {
        return f != null && f.due() != null && f.due().compareTo(threshold) > 0;
    }

    /** The sum of the figures, leaving out the single highest and the single lowest when there are three or more. */
    public static BigDecimal trimmedSum(List<BigDecimal> figures) {
        BigDecimal sum = ZERO;
        for (BigDecimal f : figures) sum = sum.add(f);
        if (figures.size() < 3) return sum;
        return sum.subtract(java.util.Collections.max(figures)).subtract(java.util.Collections.min(figures));
    }

    /**
     * A due-total held to the cap less the person's cut total (not below 0.00): that when it is above it,
     * else as it is; n/a (null) is not capped.
     */
    public static BigDecimal capped(BigDecimal due, BigDecimal cap, BigDecimal cut) {
        if (due == null || cap == null) return due;
        BigDecimal room = cap.subtract(cut == null ? ZERO : cut);
        if (room.signum() < 0) room = ZERO;
        return due.compareTo(room) <= 0 ? due : room.setScale(2);
    }

    /**
     * A person's cap: the one in force on the date of their latest claim that counts ({@code latest},
     * yyyy-mm-dd), else on the sheet's today; null when none.
     */
    public static BigDecimal capOf(SettingRepository.Dated caps, String latest, LocalDate today) {
        return SettingRepository.capOn(caps, latest != null ? LocalDate.parse(latest) : today);
    }

    /** A person's cut total on the sheet's today (0.00 when they have none). */
    public BigDecimal cutTotal(String sheetId, long personId, LocalDate today) {
        return cutTotals(sheetId, people.list(sheetId), today).getOrDefault(personId, ZERO);
    }

    /**
     * Each person's cut total on a day, by person id (only those with a cut shown): their cuts across every
     * pool they are a member of, worked out as the screen does (a pool showing no cuts adds nothing).
     */
    public Map<Long, BigDecimal> cutTotals(String sheetId, List<PersonResponse> peopleList, LocalDate today) {
        String day = today == null ? null : today.toString();
        List<PoolResponse> poolList = pools.list(sheetId);
        Map<Long, PersonResponse> byId = new LinkedHashMap<>();
        for (PersonResponse p : peopleList) byId.put(p.id(), p);
        Map<Long, PoolResponse> poolsById = new LinkedHashMap<>();
        for (PoolResponse p : poolList) poolsById.put(p.id(), p);
        java.util.Set<Long> inner = new java.util.HashSet<>();
        for (PoolResponse p : poolList)
            for (PoolResponse.Member m : p.members()) if (m.poolId() != null) inner.add(m.poolId());
        String potText = settings.potSet(sheetId);
        Long top = potText == null || potText.isEmpty() ? null : cents(potText);
        Map<Long, Long> totals = new LinkedHashMap<>();
        java.util.Set<Long> built = new java.util.HashSet<>();
        for (PoolResponse pool : poolList)
            if (!inner.contains(pool.id())) buildCuts(pool, top, day, byId, poolsById, built, totals);
        Map<Long, BigDecimal> out = new LinkedHashMap<>();
        for (Map.Entry<Long, Long> e : totals.entrySet())
            out.put(e.getKey(), BigDecimal.valueOf(e.getValue()).movePointLeft(2).setScale(2));
        return out;
    }

    private static void buildCuts(PoolResponse pool, Long pot, String day, Map<Long, PersonResponse> people,
            Map<Long, PoolResponse> poolsById, java.util.Set<Long> built, Map<Long, Long> totals) {
        built.add(pool.id());
        List<PoolResponse.Member> members = pool.members();
        int n = members.size();
        boolean[] outside = new boolean[n];
        boolean[] retired = new boolean[n];
        boolean[] held = new boolean[n];
        long[] shares = new long[n];
        long total = 0;
        for (int i = 0; i < n; i++) {
            PoolResponse.Member m = members.get(i);
            outside[i] = !memberOn(m, day);
            shares[i] = cents(m.share());
            if (!outside[i]) total += shares[i];
            if (m.personId() != null) {
                PersonResponse p = people.get(m.personId());
                retired[i] = p != null && p.retiredFrom() != null;
                held[i] = p != null && day != null && p.heldOn(day);
            }
        }
        boolean balanced = total == 10000;
        boolean anyInside = false;
        boolean allRetired = true;
        for (int i = 0; i < n; i++) {
            if (outside[i]) continue;
            anyInside = true;
            if (!retired[i]) allRetired = false;
        }
        allRetired = anyInside && allRetired;
        long[] c = null;
        if (balanced && pot != null && !allRetired) {
            boolean[] excluded = new boolean[n];
            for (int i = 0; i < n; i++) excluded[i] = retired[i] || held[i] || outside[i];
            c = cuts(pot, shares, excluded);
            for (int i = 0; i < n; i++) {
                PoolResponse.Member m = members.get(i);
                if (m.personId() != null && !outside[i]) totals.merge(m.personId(), c[i], Long::sum);
            }
        }
        for (int i = 0; i < n; i++) {
            PoolResponse.Member m = members.get(i);
            PoolResponse sub = m.poolId() == null ? null : poolsById.get(m.poolId());
            if (sub != null && !built.contains(sub.id()))
                buildCuts(sub, c == null || outside[i] ? null : c[i], day, people, poolsById, built, totals);
        }
    }

    /** Each member's cut in cents, as the pools screen works them out (the remainder to the smallest cut). */
    private static long[] cuts(long pot, long[] shares, boolean[] excluded) {
        int n = shares.length;
        long base = 0;
        for (int i = 0; i < n; i++) if (!excluded[i]) base += shares[i];
        long[] out = new long[n];
        if (base <= 0) return out;
        for (int i = 0; i < n; i++)
            out[i] = excluded[i] ? 0 : BigDecimal.valueOf(pot).multiply(BigDecimal.valueOf(shares[i]))
                    .divide(BigDecimal.valueOf(base), 0, RoundingMode.HALF_EVEN).longValue();
        int target = -1;
        for (int i = 0; i < n; i++)
            if (!excluded[i] && out[i] > 0 && (target < 0 || out[i] <= out[target])) target = i;
        if (target < 0)
            for (int i = 0; i < n; i++) if (!excluded[i] && shares[i] > 0) target = i;
        if (target >= 0) {
            long sum = 0;
            for (long v : out) sum += v;
            out[target] += pot - sum;
        }
        return out;
    }

    private static boolean memberOn(PoolResponse.Member m, String day) {
        if (day == null) return true;
        return (m.from() == null || day.compareTo(m.from()) >= 0) && (m.to() == null || day.compareTo(m.to()) <= 0);
    }

    private static long cents(String amount) {
        return new BigDecimal(amount).movePointRight(2).setScale(0, RoundingMode.HALF_EVEN).longValueExact();
    }

    /**
     * Whether a claim counts in the live totals: OPEN, PENDING or SETTLED, but not an OPEN or PENDING one
     * dated within one of its person's holds, unless a statement binds it; never one deferred on the
     * sheet's today.
     */
    public static boolean counts(ClaimResponse c, PersonResponse p, LocalDate today) {
        if (c.deferredOn(today)) return false;
        return c.status().equals("SETTLED") || (isOpen(c) && (bound(c) || !leftOut(c, p, today)));
    }

    /**
     * Whether a claim counts toward claimed and the claimed-total: as {@link #counts} (a hold, the
     * person's or the claim's own, takes nothing out of either).
     */
    public static boolean countsClaimed(ClaimResponse c, PersonResponse p, LocalDate today) {
        if (c.deferredOn(today)) return false;
        return c.status().equals("SETTLED") || (isOpen(c) && (bound(c) || !p.retiredOn(today)));
    }

    private static final java.util.regex.Pattern LOG_LINE =
            java.util.regex.Pattern.compile("^(\\S+) by .* on (\\d{4}-\\d{2}-\\d{2}) due=.*$");

    /**
     * A claim's status at the end of a date (yyyy-mm-dd), as its status log records it: the status of the
     * last line dated on or before it; null when the claim was added after it. A claim with no log read
     * has its status now.
     */
    public static String statusAt(ClaimResponse c, String end) {
        if (c.log() == null || c.log().isEmpty()) return c.status();
        String status = null;
        for (String line : c.log()) {
            java.util.regex.Matcher m = LOG_LINE.matcher(line);
            if (m.matches() && m.group(2).compareTo(end) <= 0) status = m.group(1);
        }
        return status;
    }

    /**
     * Whether a claim counts in a period ending on {@code end}: by the status it had at the end of that day
     * (OPEN, PENDING or SETTLED); never one deferred on the sheet's today, nor one open then, dated within
     * one of its person's holds and not bound by a statement.
     */
    public static boolean countsAtEnd(ClaimResponse c, PersonResponse p, LocalDate today, String end) {
        String status = statusAt(c, end);
        if (status == null || c.deferredOn(today)) return false;
        boolean open = status.equals("OPEN") || status.equals("PENDING");
        if (!open && !status.equals("SETTLED")) return false;
        // The hold leaves out a claim that is still open (as bound(), by its status now).
        return !(isOpen(c) && !bound(c) && leftOut(c, p, today));
    }

    /**
     * Whether an OPEN or PENDING claim unbound by a statement is left out of the live totals: its person's
     * retirement date is reached (the sheet's today on or after it). A hold (the person's or the claim's
     * own) no longer leaves it out; a hold only pauses the person's pool cut.
     */
    public static boolean leftOut(ClaimResponse c, PersonResponse p, LocalDate today) {
        return p.retiredOn(today);
    }

    /** Whether a claim is open: OPEN, or PENDING a steward's approval (handled like OPEN). */
    public static boolean isOpen(ClaimResponse c) {
        return c.status().equals("OPEN") || c.status().equals("PENDING");
    }

    /** Whether a claim's due is bound by its person's last statement: stated (PENDING included). */
    public static boolean bound(ClaimResponse c) {
        return c.stated();
    }

    /**
     * What a claim's late charge depends on: the sheet's today, its terms (days) in force today, and the
     * late percents by from-date (each 30-day boundary is charged at the one in force on that boundary date).
     */
    public record Late(LocalDate today, int terms, SettingRepository.Dated pcts,
            java.util.function.ToIntFunction<ClaimResponse> grace) {
        public Late(LocalDate today, int terms, SettingRepository.Dated pcts) {
            this(today, terms, pcts, c -> 0);
        }

        /**
         * The day a claim's lateness counts from: its due-by (else its date plus the terms) plus the grace
         * days of its person's grade in force on its date, in force on that date.
         */
        public LocalDate lateFrom(ClaimResponse c) {
            LocalDate dueBy = c.dueBy() != null ? LocalDate.parse(c.dueBy()) : LocalDate.parse(c.date()).plusDays(terms);
            return grace == null ? dueBy : dueBy.plusDays(grace.applyAsInt(c));
        }

        /** The late percent in force on a date (yyyy-mm-dd). */
        public BigDecimal pctOn(String date) {
            String v = pcts.on(date);
            return v == null || v.isEmpty() ? SettingRepository.DEFAULT_LATE_PCT : new BigDecimal(v).setScale(2);
        }
    }

    /** The sheet's policy date now: as set, else the sheet's today (null when neither). */
    public LocalDate policy(String sheetId) {
        return settings.policyDate(sheetId, sheets.today(sheetId));
    }

    /** How a claim's live figures round under the sheet's policy date now (see {@link #rounding(String, LocalDate)}). */
    public RoundingMode rounding(String sheetId, ClaimResponse c) {
        String date = c.date();
        if (c.isCorrection()) {
            ClaimResponse corrected = claims.findByNumber(sheetId, c.corrects());
            if (corrected != null) date = corrected.date();
        }
        return rounding(date, policy(sheetId), settings.roundings(sheetId));
    }

    /**
     * How a claim dated {@code date} (yyyy-mm-dd) rounds: by the rounding mode in force on that date when
     * one is, else by the policy date (see {@link #rounding(String, LocalDate)}).
     */
    public static RoundingMode rounding(String date, LocalDate policy, SettingRepository.Dated modes) {
        String m = modes == null || date == null ? null : modes.on(LocalDate.parse(date));
        if ("half-up".equals(m)) return RoundingMode.HALF_UP;
        if ("half-even".equals(m)) return RoundingMode.HALF_EVEN;
        return rounding(date, policy);
    }

    /**
     * How a claim dated {@code date} (yyyy-mm-dd) rounds: half up when it is before the policy date,
     * half to even on or after it (or when there is no policy date).
     */
    public static RoundingMode rounding(String date, LocalDate policy) {
        return policy != null && date != null && LocalDate.parse(date).isBefore(policy)
                ? RoundingMode.HALF_UP : RoundingMode.HALF_EVEN;
    }

    /** The date a claim rounds by: a correction's is the date of the claim it corrects, else its own. */
    private static String roundDate(ClaimResponse c, Map<String, String> datesByNumber) {
        if (c.isCorrection()) {
            String d = datesByNumber.get(c.corrects());
            if (d != null) return d;
        }
        return c.date();
    }

    /** Each numbered claim's date, by its number. */
    private static Map<String, String> datesByNumber(List<ClaimResponse> list) {
        Map<String, String> m = new java.util.HashMap<>();
        for (ClaimResponse c : list) if (c.number() != null) m.put(c.number(), c.date());
        return m;
    }

    /** Whether a claim is overdue: open, and its due-by (else its date plus the terms) is before the sheet's today. */
    public static boolean isOverdue(ClaimResponse c, Late late) {
        if (!isOpen(c) || late == null || late.today() == null || c.deferredOn(late.today())) return false;
        return late.lateFrom(c).isBefore(late.today());
    }

    /** The sheet's late terms now. */
    public Late late(String sheetId) {
        Map<Long, PersonResponse> byId = new java.util.HashMap<>();
        for (PersonResponse p : people.list(sheetId)) byId.put(p.id(), p);
        Map<String, SettingRepository.Dated> graces = settings.graces(sheetId);
        return new Late(sheets.today(sheetId), settings.terms(sheetId), settings.latePcts(sheetId), c -> {
            PersonResponse p = byId.get(c.personId());
            if (p == null) return 0;
            SettingRepository.Dated g = graces.get(p.gradeOn(c.date()));
            String v = g == null ? null : g.on(LocalDate.parse(c.date()));
            return v == null ? 0 : Integer.parseInt(v);
        });
    }

    /**
     * A claim's due: settled (its late charge frozen in), else bound by the last statement (its due as
     * shown then, late charge included: it no longer follows the sheet's today), else live at its date's
     * rate, at least the floor, plus its late charge on that floored figure; null when none.
     */
    private static BigDecimal claimDue(ClaimResponse c, String pct, SettingRepository.Dated floor, Late late, RoundingMode mode) {
        if (c.settledDue() != null) return new BigDecimal(c.settledDue());
        if (bound(c)) return boundDue(c);
        return dueOn(c, liveDue(c.amount(), pct == null ? null : new BigDecimal(pct), mode), floorOf(c, floor), late, mode);
    }

    /** A bound claim's due: the figure its statement bound, late charge and floor included; null when n/a. */
    public static BigDecimal boundDue(ClaimResponse c) {
        return c.statedDue() == null ? null : new BigDecimal(c.statedDue());
    }

    /**
     * An unsettled claim's live due on its figure: the figure held to at least the floor (none for a
     * correction), plus its late charge worked out on that floored figure; null when there is no figure
     * (n/a is not floored).
     */
    public static BigDecimal dueOn(ClaimResponse c, BigDecimal figure, BigDecimal floor, Late late, RoundingMode mode) {
        if (figure == null) return null;
        BigDecimal floored = floor != null && figure.compareTo(floor) < 0 ? floor.setScale(2) : figure;
        return floored.add(lateCharge(c, floored, late, mode));
    }

    /**
     * A claim's late charge on its figure: while it is OPEN (or PENDING) and past its due-by (fixed when it was created) on the sheet's today, for every full 30 days it is
     * overdue (each boundary: the due-by plus 30, 60, 90 ... days) the late percent in force on that
     * boundary date of the figure plus the charges of the boundaries before it (compounding), rounded to
     * two decimals by {@code mode}, the charges added up; 0.00 otherwise (and always for a correction or a waived claim).
     * A statement binds it into the claim's bound due (see {@link #boundDue}).
     */
    public static BigDecimal lateCharge(ClaimResponse c, BigDecimal figure, Late late, RoundingMode mode) {
        if (figure == null || late == null || late.today() == null || !isOpen(c) || c.deferredOn(late.today())) return ZERO;
        if (c.isCorrection() || c.waived()) return ZERO;
        // The 30-day boundaries count from the due-by plus the grace.
        LocalDate dueBy = late.lateFrom(c);
        if (!dueBy.isBefore(late.today())) return ZERO;
        long periods = ChronoUnit.DAYS.between(dueBy, late.today()) / 30;
        BigDecimal total = ZERO;
        for (long k = 1; k <= periods; k++) {
            BigDecimal pct = late.pctOn(dueBy.plusDays(30 * k).toString());
            if (pct.signum() == 0) continue;
            // Compounds: each boundary is charged on the figure plus the charges of the boundaries before it.
            total = total.add(figure.add(total).multiply(pct).divide(HUNDRED, 2, mode));
        }
        return total;
    }

    /** The floor a claim's live due is held to: none for a correction, else the sheet's floor in force on its date. */
    public static BigDecimal floorOf(ClaimResponse c, SettingRepository.Dated floors) {
        if (c.isCorrection()) return null;
        String v = floors.on(c.date());
        return v == null || v.isEmpty() ? SettingRepository.DEFAULT_FLOOR : new BigDecimal(v).setScale(2);
    }

    /**
     * A claim's live figure: its amount at a percent rate, rounded to two decimals by {@code mode} (not
     * floored: the floor is applied before the late charge, see {@link #dueOn}); null when there is no rate.
     */
    public static BigDecimal liveDue(String amount, BigDecimal pct, RoundingMode mode) {
        if (pct == null) return null;
        return new BigDecimal(amount).multiply(pct).divide(HUNDRED, 2, mode);
    }

    /** The grade's rate in force on a date (yyyy-mm-dd), the sheet's own else its nearest ancestor's. */
    private static String rateAt(List<RateResponse> list, String grade, String date) {
        return RateResponse.rateAt(list, grade, date);
    }

    /** The grade's rate that applies to a claim dated on a date (see {@link RateResponse#rateAt(List, String, String, Long)}). */
    private static String rateAt(List<RateResponse> list, String grade, String date, long claimId) {
        return RateResponse.rateAt(list, grade, date, claimId);
    }
}
