package net.officefloor.hq.app.rollup;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.claim.Claim;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.claim.ClaimShares;
import net.officefloor.hq.app.claim.ClaimStatus;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.rate.Rate;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.setting.SettingsRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/**
 * Works out a sheet's figures as the screen shows them (a person's claimed leaves out claims that correct another; a hold leaves nothing out; a person's unstated OPEN and PENDING claims once their retirement date is reached count in none; a shared claim's due goes to its holders, each their part — the amount times their share divided by 100, times the rate of their own grade in force on the claim's date divided by 100, rounded like the claim (0.00 with no rate); a settled claim keeps its parts frozen, the settled due times the share divided by 100, rounded half to even — and its own person keeps the rest, in the due-total and the settled-total), and audits what a change moved: one ROLLUP line per
 * person whose claimed, due-total or overdue-total changed (people in list position order; a new person
 * counts as changed), then a TOTALS line when the sheet's claimed-total, due-total or overdue-total changed,
 * then, with an alert threshold set, one ALERT line per person (in list order) whose due-total went from at or
 * below it (or n/a, or a new person) to above it.
 */
@Service
public class Rollup {

    private final PersonRepository people;
    private final ClaimRepository claims;
    private final RateRepository rates;
    private final SettingsRepository settings;
    private final JdbcTemplate jdbc;
    private final Audit audit;
    private final ClaimShares shares;
    private final net.officefloor.hq.app.pool.PoolCuts poolCuts;

    public Rollup(PersonRepository people, ClaimRepository claims, RateRepository rates,
            SettingsRepository settings, JdbcTemplate jdbc, Audit audit, ClaimShares shares,
            net.officefloor.hq.app.pool.PoolCuts poolCuts) {
        this.shares = shares;
        this.poolCuts = poolCuts;
        this.settings = settings;
        this.people = people;
        this.claims = claims;
        this.rates = rates;
        this.jdbc = jdbc;
        this.audit = audit;
    }

    /** The sheet's figures now (empty when the sheet does not exist yet). */
    public Figures figures(String sheetId) {
        List<LocalDate> todays = jdbc.query("SELECT today FROM sheet WHERE id = ?",
                (rs, i) -> rs.getDate(1).toLocalDate(), sheetId);
        if (todays.isEmpty()) return Figures.empty();
        LocalDate today = todays.get(0);
        List<Rate> rateList = rates.effective(sheetId);
        LocalDate policy = settings.policyDate(sheetId, today);
        Map<Long, Long> cutBy = poolCuts.byPerson(sheetId, today);
        List<Claim> claimList = claims.list(sheetId);
        Map<Long, List<ClaimShares.Share>> shared = shares.bySheet(sheetId);
        List<Person> personList = people.list(sheetId);
        // each person's due and settled figures before the cap, and whether they keep a figure whatever the rates
        Map<Long, long[]> sums = new LinkedHashMap<>();
        Map<Long, Boolean> keeps = new java.util.HashMap<>();
        for (Person p : personList) sums.put(p.id(), new long[2]);
        Map<Long, Long> claimedBy = new java.util.HashMap<>();
        Map<Long, Long> overdueBy = new java.util.HashMap<>();
        Map<Long, Integer> overdueCountBy = new java.util.HashMap<>();
        // the date of each person's latest claim that counts: their cap is the one in force on it
        Map<Long, LocalDate> latestBy = new java.util.HashMap<>();
        for (Person p : personList) {
            long claimed = 0;
            long overdue = 0;
            int overdueCount = 0;
            boolean kept = false;
            long[] own = sums.get(p.id());
            for (Claim c : claimList) {
                if (c.personId() != p.id() || !p.countsClaimed(c, today)) continue;
                if (!c.correctsAnother()) claimed += c.amountCents();
                if (!p.countsLive(c, today)) continue;
                latestBy.merge(p.id(), c.date(), (a, b) -> a.isAfter(b) ? a : b);
                boolean halfUp = c.roundsHalfUp(claimList, policy, settings.rounding(sheetId, c.date()));
                Long live = Rate.forClaim(rateList, p.gradeOn(c.date()), c.date(), c.addedMark())
                        .map(r -> Claim.dueCents(c.amountCents(), r.basisPoints(), halfUp)).orElse(null);
                int grace = p.graceOn(settings, c.date());
                Long figure = c.dueWithCharge(c.figure(live), today, d -> settings.latePct(sheetId, d), settings.floor(sheetId, c.date()), halfUp, grace);
                if (c.keepsFigure() || p.figuredAtEarlierGrade(c, live, today)) kept = true;
                long fig = figure == null ? 0 : figure;
                boolean scored = c.status() == ClaimStatus.SETTLED && !c.correctsAnother();
                // each holder of a share takes their part of the claim's due; its own person keeps the rest
                // (a settled claim keeps its parts frozen: each the settled due times the share; otherwise each
                // holder's part is the amount times their share times the rate of their own grade on the claim's date)
                long ownPart = fig;
                boolean frozen = c.status() == ClaimStatus.SETTLED;
                if (figure != null || !frozen) {
                    for (ClaimShares.Share h : shared.getOrDefault(c.id(), List.of())) {
                        long[] theirs = sums.get(h.personId());
                        if (theirs == null) continue;
                        long part;
                        if (frozen) {
                            part = ClaimShares.part(fig, h.shareBp());
                            keeps.put(h.personId(), true);
                        } else {
                            Person holder = byIdOf(personList, h.personId());
                            Long rateBp = holder == null ? null
                                    : Rate.forClaim(rateList, holder.gradeOn(c.date()), c.date(), c.addedMark())
                                            .map(Rate::basisPoints).orElse(null);
                            part = rateBp == null ? 0 : ClaimShares.holderPart(c.amountCents(), h.shareBp(), rateBp, halfUp);
                            if (rateBp != null) keeps.put(h.personId(), true);
                        }
                        ownPart -= part;
                        theirs[0] += part;
                        if (scored) theirs[1] += part;
                    }
                }
                own[0] += ownPart;
                if (scored) own[1] += ownPart;
                if (c.overdue(today, grace)) {
                    overdue += fig;
                    overdueCount++;
                }
            }
            if (kept) keeps.put(p.id(), true);
            claimedBy.put(p.id(), claimed);
            overdueBy.put(p.id(), overdue);
            overdueCountBy.put(p.id(), overdueCount);
        }
        Map<Long, Figures.PersonFigures> byPerson = new LinkedHashMap<>();
        long claimedTotal = 0;
        List<Long> dueFigures = new java.util.ArrayList<>();
        List<Long> overdueFigures = new java.util.ArrayList<>();
        for (Person p : personList) {
            long[] sum = sums.get(p.id());
            boolean kept = keeps.getOrDefault(p.id(), false);
            Long cap = settings.cap(sheetId, latestBy.getOrDefault(p.id(), today));
            Long personDue = net.officefloor.hq.app.setting.Cap.capped(
                    !kept && Rate.inForce(rateList, p.gradeOn(today), today).isEmpty() ? null : sum[0],
                    net.officefloor.hq.app.setting.Cap.less(cap, cutBy.getOrDefault(p.id(), 0L)));
            long claimed = claimedBy.get(p.id());
            long overdue = overdueBy.get(p.id());
            byPerson.put(p.id(), new Figures.PersonFigures(p.name(), claimed, personDue, overdue, sum[1], overdueCountBy.get(p.id())));
            claimedTotal += claimed;
            if (personDue != null) dueFigures.add(personDue);
            overdueFigures.add(overdue);
        }
        return new Figures(byPerson, claimedTotal, trimmedSum(dueFigures), trimmedSum(overdueFigures));
    }

    private static Person byIdOf(List<Person> personList, long id) {
        for (Person p : personList) if (p.id() == id) return p;
        return null;
    }

    /**
     * The sum of the people's figures, leaving out the single highest and the single lowest when there are
     * three or more figures.
     */
    static long trimmedSum(List<Long> figures) {
        long sum = 0;
        for (long f : figures) sum += f;
        if (figures.size() < 3) return sum;
        long max = figures.stream().mapToLong(Long::longValue).max().getAsLong();
        long min = figures.stream().mapToLong(Long::longValue).min().getAsLong();
        return sum - max - min;
    }

    /**
     * Each claim's due in cents as shown now, by claim id, for the claims that count (OPEN, PENDING and SETTLED) of
     * a person still on the sheet: its settled due, else its stated figure, else its live due at its person's grade's
     * rate in force on its date, with its late charge on the sheet's today on top (0 when it has no figure).
     */
    public Map<Long, Long> countingDueByClaim(String sheetId) {
        List<Rate> rateList = rates.effective(sheetId);
        List<LocalDate> todays = jdbc.query("SELECT today FROM sheet WHERE id = ?",
                (rs, i) -> rs.getDate(1).toLocalDate(), sheetId);
        LocalDate today = todays.isEmpty() ? LocalDate.now() : todays.get(0);
        LocalDate policy = settings.policyDate(sheetId, today);
        Map<Long, Person> byId = new LinkedHashMap<>();
        for (Person p : people.list(sheetId)) byId.put(p.id(), p);
        Map<Long, Long> out = new LinkedHashMap<>();
        List<Claim> claimList = claims.list(sheetId);
        for (Claim c : claimList) {
            if (!c.counts()) continue;
            Person p = byId.get(c.personId());
            if (p == null) continue;
            boolean halfUp = c.roundsHalfUp(claimList, policy, settings.rounding(sheetId, c.date()));
            Long live = Rate.forClaim(rateList, p.gradeOn(c.date()), c.date(), c.addedMark())
                    .map(r -> Claim.dueCents(c.amountCents(), r.basisPoints(), halfUp)).orElse(null);
            Long figure = c.settledDueCents() != null ? Long.valueOf(c.settledDueCents())
                    : c.dueWithCharge(c.figure(live), today, d -> settings.latePct(sheetId, d), settings.floor(sheetId, c.date()), halfUp,
                            p.graceOn(settings, c.date()));
            out.put(c.id(), figure == null ? 0 : figure);
        }
        return out;
    }

    /**
     * The due-total in cents for the dates from..to (inclusive): the sum of everyone's (see
     * {@link #periodDueByPerson}).
     */
    public long periodDue(String sheetId, LocalDate from, LocalDate to) {
        return periodDueByPerson(sheetId, from, to).values().stream().mapToLong(Long::longValue).sum();
    }

    /**
     * Each person's due-total in cents for the dates from..to (inclusive), by person id in the order they were
     * added (0 with nothing that counts): their claims due by in it (their period is that of their due-by) counted by the status each had at the end of
     * {@code to}, as its status log records it (OPEN, PENDING and SETTLED count; a claim not yet added then does
     * not), and not left out by the live rules (deferred past the sheet's today, or unstated, open now and
     * their retirement date reached on the sheet's today). Each adds its due as shown now — its settled due, else its stated figure,
     * else its live due at its person's grade's rate in force on its date (a claim with no figure adds nothing) —
     * with its late charge on the sheet's today on top.
     */
    public Map<Long, Long> periodDueByPerson(String sheetId, LocalDate from, LocalDate to) {
        List<Rate> rateList = rates.effective(sheetId);
        List<LocalDate> todays = jdbc.query("SELECT today FROM sheet WHERE id = ?",
                (rs, i) -> rs.getDate(1).toLocalDate(), sheetId);
        LocalDate today = todays.isEmpty() ? LocalDate.now() : todays.get(0);
        LocalDate policy = settings.policyDate(sheetId, today);
        Map<Long, Person> byId = new LinkedHashMap<>();
        for (Person p : people.list(sheetId)) byId.put(p.id(), p);
        Map<Long, Long> out = new LinkedHashMap<>();
        for (Long id : byId.keySet()) out.put(id, 0L);
        Map<Long, ClaimStatus> atEnd = statusesAt(sheetId, to);
        List<Claim> claimList = claims.list(sheetId);
        for (Claim c : claimList) {
            if (c.dueBy().isBefore(from) || c.dueBy().isAfter(to)) continue;
            ClaimStatus endStatus = atEnd.get(c.id());
            if (endStatus == null || !(endStatus.isOpen() || endStatus == ClaimStatus.SETTLED)) continue;
            Person p = byId.get(c.personId());
            if (p == null || c.deferredOn(today)
                    || p.leftOut(c, today)) continue;
            boolean halfUp = c.roundsHalfUp(claimList, policy, settings.rounding(sheetId, c.date()));
            Long live = Rate.forClaim(rateList, p.gradeOn(c.date()), c.date(), c.addedMark())
                    .map(r -> Claim.dueCents(c.amountCents(), r.basisPoints(), halfUp)).orElse(null);
            Long figure = c.settledDueCents() != null ? Long.valueOf(c.settledDueCents())
                    : c.dueWithCharge(c.figure(live), today, d -> settings.latePct(sheetId, d), settings.floor(sheetId, c.date()), halfUp,
                            p.graceOn(settings, c.date()));
            out.merge(p.id(), figure == null ? 0 : figure, Long::sum);
        }
        return out;
    }

    /**
     * Each person's carried figure in cents for the period from..to (inclusive), by person id in the order they were
     * added (0 with nothing carried): their claims due by in another of the sheet's periods that ends before
     * {@code from}, still OPEN or PENDING at the end of {@code to} as the status log records it, and not left out by
     * the live rules (as in {@link #periodDueByPerson}), each adding its due as shown now (as there); plus the
     * person's opening balances pasted for the period.
     */
    public Map<Long, Long> periodCarriedByPerson(String sheetId, LocalDate from, LocalDate to) {
        List<Rate> rateList = rates.effective(sheetId);
        List<LocalDate> todays = jdbc.query("SELECT today FROM sheet WHERE id = ?",
                (rs, i) -> rs.getDate(1).toLocalDate(), sheetId);
        LocalDate today = todays.isEmpty() ? LocalDate.now() : todays.get(0);
        LocalDate policy = settings.policyDate(sheetId, today);
        List<LocalDate[]> periods = jdbc.query("SELECT from_date, to_date FROM period WHERE sheet_id = ?",
                (rs, i) -> new LocalDate[] { rs.getDate(1).toLocalDate(), rs.getDate(2).toLocalDate() }, sheetId);
        Map<Long, Person> byId = new LinkedHashMap<>();
        for (Person p : people.list(sheetId)) byId.put(p.id(), p);
        Map<Long, Long> out = new LinkedHashMap<>();
        for (Long id : byId.keySet()) out.put(id, 0L);
        Map<Long, ClaimStatus> atEnd = statusesAt(sheetId, to);
        List<Claim> claimList = claims.list(sheetId);
        for (Claim c : claimList) {
            LocalDate[] own = periods.stream()
                    .filter(d -> !c.dueBy().isBefore(d[0]) && !c.dueBy().isAfter(d[1])).findFirst().orElse(null);
            if (own == null || !own[1].isBefore(from)) continue;
            ClaimStatus endStatus = atEnd.get(c.id());
            if (endStatus == null || !endStatus.isOpen()) continue;
            Person p = byId.get(c.personId());
            if (p == null || c.deferredOn(today) || p.leftOut(c, today)) continue;
            boolean halfUp = c.roundsHalfUp(claimList, policy, settings.rounding(sheetId, c.date()));
            Long live = Rate.forClaim(rateList, p.gradeOn(c.date()), c.date(), c.addedMark())
                    .map(r -> Claim.dueCents(c.amountCents(), r.basisPoints(), halfUp)).orElse(null);
            Long figure = c.settledDueCents() != null ? Long.valueOf(c.settledDueCents())
                    : c.dueWithCharge(c.figure(live), today, d -> settings.latePct(sheetId, d), settings.floor(sheetId, c.date()), halfUp,
                            p.graceOn(settings, c.date()));
            out.merge(p.id(), figure == null ? 0 : figure, Long::sum);
        }
        // opening balances pasted for this period add to the carried figure of a person still on the sheet
        jdbc.query("SELECT o.person_id, SUM(o.amount_cents) FROM opening o JOIN period pd ON pd.id = o.period_id"
                + " WHERE o.sheet_id = ? AND pd.sheet_id = ? AND pd.from_date = ? AND pd.to_date = ? GROUP BY o.person_id",
                (org.springframework.jdbc.core.RowCallbackHandler) rs -> {
                    if (out.containsKey(rs.getLong(1))) out.merge(rs.getLong(1), rs.getLong(2), Long::sum);
                }, sheetId, sheetId, java.sql.Date.valueOf(from), java.sql.Date.valueOf(to));
        return out;
    }

    /**
     * Each person's open figure in cents at the end of a day, by person id in the order they were added (0 with
     * nothing open): their claims due by in one of the given periods (each from..to, inclusive), still OPEN or
     * PENDING at the end of {@code end} as the status log records it, and not left out by the live rules (as in
     * {@link #periodDueByPerson}), each adding its due as shown now (as there).
     */
    public Map<Long, Long> openAtEndByPerson(String sheetId, List<LocalDate[]> periods, LocalDate end) {
        List<Rate> rateList = rates.effective(sheetId);
        List<LocalDate> todays = jdbc.query("SELECT today FROM sheet WHERE id = ?",
                (rs, i) -> rs.getDate(1).toLocalDate(), sheetId);
        LocalDate today = todays.isEmpty() ? LocalDate.now() : todays.get(0);
        LocalDate policy = settings.policyDate(sheetId, today);
        Map<Long, Person> byId = new LinkedHashMap<>();
        for (Person p : people.list(sheetId)) byId.put(p.id(), p);
        Map<Long, Long> out = new LinkedHashMap<>();
        for (Long id : byId.keySet()) out.put(id, 0L);
        Map<Long, ClaimStatus> atEnd = statusesAt(sheetId, end);
        List<Claim> claimList = claims.list(sheetId);
        for (Claim c : claimList) {
            boolean inYear = periods.stream().anyMatch(d -> !c.dueBy().isBefore(d[0]) && !c.dueBy().isAfter(d[1]));
            if (!inYear) continue;
            ClaimStatus endStatus = atEnd.get(c.id());
            if (endStatus == null || !endStatus.isOpen()) continue;
            Person p = byId.get(c.personId());
            if (p == null || c.deferredOn(today) || p.leftOut(c, today)) continue;
            boolean halfUp = c.roundsHalfUp(claimList, policy, settings.rounding(sheetId, c.date()));
            Long live = Rate.forClaim(rateList, p.gradeOn(c.date()), c.date(), c.addedMark())
                    .map(r -> Claim.dueCents(c.amountCents(), r.basisPoints(), halfUp)).orElse(null);
            Long figure = c.settledDueCents() != null ? Long.valueOf(c.settledDueCents())
                    : c.dueWithCharge(c.figure(live), today, d -> settings.latePct(sheetId, d), settings.floor(sheetId, c.date()), halfUp,
                            p.graceOn(settings, c.date()));
            out.merge(p.id(), figure == null ? 0 : figure, Long::sum);
        }
        return out;
    }

    /** Each claim's status at the end of a day, by claim id, as its status log records it (none when not yet added). */
    private Map<Long, ClaimStatus> statusesAt(String sheetId, LocalDate end) {
        Map<Long, ClaimStatus> out = new java.util.HashMap<>();
        jdbc.query("SELECT claim_id, status FROM claim_log WHERE sheet_id = ? AND on_date <= ? ORDER BY id",
                rs -> {
                    out.put(rs.getLong("claim_id"), ClaimStatus.valueOf(rs.getString("status")));
                }, sheetId, java.sql.Date.valueOf(end));
        return out;
    }

    /** Audits the figures that moved on the sheet since {@code before}, by the user. */
    public void record(String sheetId, String user, Figures before) {
        record(sheetId, user, before, false);
    }

    /**
     * Audits the figures that moved on the sheet since {@code before}, by the user; with {@code leaving} (someone
     * just left the sheet) the TOTALS line is written whenever the totals changed, even when nobody's ROLLUP moved.
     */
    public void record(String sheetId, String user, Figures before, boolean leaving) {
        record(sheetId, user, before, figures(sheetId), leaving);
    }

    /** Audits the figures that moved on the sheet from {@code before} to {@code after}, by the user. */
    public void record(String sheetId, String user, Figures before, Figures after) {
        record(sheetId, user, before, after, false);
    }

    private void record(String sheetId, String user, Figures before, Figures after, boolean leaving) {
        boolean moved = leaving;
        for (Map.Entry<Long, Figures.PersonFigures> e : after.people().entrySet()) {
            Figures.PersonFigures now = e.getValue();
            if (now.sameFiguresAs(before.people().get(e.getKey()))) continue;
            moved = true;
            audit.record(AuditLine.of("ROLLUP", sheetId, user, "person=" + now.name(),
                    "claimed=" + Claim.money(now.claimed()),
                    "due-total=" + (now.due() == null ? "n/a" : Claim.money(now.due())),
                    "overdue-total=" + Claim.money(now.overdue())));
        }
        if (moved && (after.claimedTotal() != before.claimedTotal() || after.dueTotal() != before.dueTotal()
                || after.overdueTotal() != before.overdueTotal())) {
            audit.record(AuditLine.of("TOTALS", sheetId, user, "claimed-total=" + Claim.money(after.claimedTotal()),
                    "due-total=" + Claim.money(after.dueTotal()),
                    "overdue-total=" + Claim.money(after.overdueTotal())));
        }
        Long threshold = settings.alertThreshold(sheetId);
        if (threshold == null) return;
        for (Map.Entry<Long, Figures.PersonFigures> e : after.people().entrySet()) {
            Figures.PersonFigures now = e.getValue();
            if (now.due() == null || now.due() <= threshold) continue;
            Figures.PersonFigures was = before.people().get(e.getKey());
            if (was != null && was.due() != null && was.due() > threshold) continue;
            audit.record(AuditLine.of("ALERT", sheetId, user, "name=" + now.name(),
                    "due-total=" + Claim.money(now.due())));
        }
    }
}
