package net.officefloor.hq.app;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import net.officefloor.hq.app.claim.Claim;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.setting.SettingRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/**
 * Follows a change in the audit with the figures it moved: one ROLLUP line per person whose claimed
 * due-total or overdue-total changed (people in the order they were added; a new person counts as changed), then a
 * TOTALS line when the sheet's claimed-total, due-total or overdue-total changed (the due-total and overdue-total
 * leave out the single highest and single lowest person's figure when three or more people have one). The figures last reported are kept
 * in the rollup table, so the change is compared against them. Then, while the sheet has an alert threshold,
 * one ALERT line per person (in list order) whose due-total went from at or below it (or none) to above it. Call it last in every change, after the
 * change's own audit lines, within the change's transaction.
 */
@Service
public class Rollup {

    private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2);

    /** A person's claimed, due-total (null for n/a) and overdue-total figures. */
    public record Figures(BigDecimal claimed, BigDecimal due, BigDecimal overdue) {
    }

    private final JdbcTemplate jdbc;
    private final PersonRepository people;
    private final ClaimRepository claims;
    private final Audit audit;
    private final SettingRepository settings;
    private final net.officefloor.hq.app.pool.PoolRepository pools;

    public Rollup(JdbcTemplate jdbc, PersonRepository people, ClaimRepository claims, Audit audit,
            SettingRepository settings, net.officefloor.hq.app.pool.PoolRepository pools) {
        this.settings = settings;
        this.pools = pools;
        this.jdbc = jdbc;
        this.people = people;
        this.claims = claims;
        this.audit = audit;
    }

    /** Records the figures the change moved on the sheet, by the user. */
    public void record(String sheetId, String user) {
        record(sheetId, user, List.of());
    }

    /** The figures last reported on the sheet, by person: to report a change made of several others as one (see {@link #recordSince}). */
    public Map<Long, Figures> reported(String sheetId) {
        Map<Long, Figures> found = new HashMap<>();
        jdbc.query("SELECT person_id, claimed, due_total, overdue_total FROM rollup WHERE sheet_id = ?",
                rs -> {
                    found.put(rs.getLong(1), new Figures(rs.getBigDecimal(2).setScale(2), money(rs.getBigDecimal(3)),
                            rs.getBigDecimal(4).setScale(2)));
                }, sheetId);
        return found;
    }

    /**
     * Records the figures a change made of several others (each already followed by its own lines) moved
     * as a whole: against the figures reported before it began (taken with {@link #reported}).
     */
    public void recordSince(String sheetId, String user, Map<Long, Figures> before) {
        jdbc.update("DELETE FROM rollup WHERE sheet_id = ?", sheetId);
        before.forEach((personId, f) -> jdbc.update(
                "INSERT INTO rollup (sheet_id, person_id, claimed, due_total, overdue_total) VALUES (?, ?, ?, ?, ?)",
                sheetId, personId, f.claimed(), f.due(), f.overdue()));
        record(sheetId, user);
    }

    /**
     * Drops the figures last reported for a person who is leaving the sheet, so their row can go: the
     * figures dropped (null when none were reported), to be counted in the next record as they stood.
     */
    public Figures forget(String sheetId, long personId) {
        List<Figures> found = jdbc.query("SELECT claimed, due_total, overdue_total FROM rollup WHERE sheet_id = ? AND person_id = ?",
                (rs, n) -> new Figures(rs.getBigDecimal(1).setScale(2), money(rs.getBigDecimal(2)), rs.getBigDecimal(3).setScale(2)),
                sheetId, personId);
        jdbc.update("DELETE FROM rollup WHERE sheet_id = ? AND person_id = ?", sheetId, personId);
        return found.isEmpty() ? null : found.get(0);
    }

    /**
     * Records the figures the change moved on the sheet, by the user, counting in the sheet's figures
     * before the change those of the people the change took off the sheet (dropped with forget).
     */
    public void record(String sheetId, String user, List<Figures> departed) {
        record(sheetId, user, departed, false);
    }

    /**
     * Reports every person's figures and the sheet's totals whatever they were before: for a sheet whose
     * contents arrived all at once (a clone), so its first lines state where it stands.
     */
    public void recordAll(String sheetId, String user) {
        record(sheetId, user, List.of(), true);
    }

    /**
     * After a change to the sheet's rates, brings the figures last reported on each clone that falls back on
     * them through its source (see {@link net.officefloor.hq.app.rate.RateRepository#fallbacksOf}) up to where
     * they now stand, writing no lines: the change is the source's, not the clone's, so the clone's next
     * change reports only what that change moves. A sheet that reaches it through its own parents is left as is.
     */
    public void followSource(String sheetId) {
        for (String clone : jdbc.queryForList("SELECT id FROM sheet WHERE cloned_from IS NOT NULL AND id <> ? ORDER BY id",
                String.class, sheetId)) {
            if (SettingRepository.ancestorsOf(jdbc, clone, SettingRepository.PARENT_LEVELS).contains(sheetId)) continue;
            if (!net.officefloor.hq.app.rate.RateRepository.fallbacksOf(jdbc, clone).contains(sheetId)) continue;
            var today = people.today(clone);
            BigDecimal cap = anyCap(clone);
            Map<Long, BigDecimal> cuts = cutTotals(clone, cap);
            for (Person person : people.list(clone)) {
                Figures now = figures(clone, person, today, cap, cuts);
                jdbc.update("UPDATE rollup SET claimed = ?, due_total = ?, overdue_total = ? WHERE sheet_id = ? AND person_id = ?",
                        now.claimed(), now.due(), now.overdue(), clone, person.id());
            }
        }
    }

    private void record(String sheetId, String user, List<Figures> departed, boolean always) {
        // Lock the sheet so concurrent changes report their figures one after the other.
        jdbc.query("SELECT id FROM sheet WHERE id = ? FOR UPDATE", (rs, n) -> rs.getString(1), sheetId);
        Map<Long, Figures> before = new HashMap<>();
        jdbc.query("SELECT person_id, claimed, due_total, overdue_total FROM rollup WHERE sheet_id = ?",
                rs -> {
                    before.put(rs.getLong(1), new Figures(rs.getBigDecimal(2).setScale(2), money(rs.getBigDecimal(3)),
                            rs.getBigDecimal(4).setScale(2)));
                }, sheetId);
        var today = people.today(sheetId);
        BigDecimal cap = anyCap(sheetId);
        Map<Long, BigDecimal> cuts = cutTotals(sheetId, cap);
        BigDecimal threshold = settings.alertThreshold(sheetId);
        List<String> alerts = new ArrayList<>();
        BigDecimal claimedBefore = ZERO, claimedAfter = ZERO;
        List<BigDecimal> duesBefore = new ArrayList<>(), duesAfter = new ArrayList<>();
        List<BigDecimal> overduesBefore = new ArrayList<>(), overduesAfter = new ArrayList<>();
        List<Figures> reported = new ArrayList<>(before.values());
        reported.addAll(departed);
        for (Figures f : reported) {
            claimedBefore = claimedBefore.add(f.claimed());
            if (f.due() != null) duesBefore.add(f.due());
            overduesBefore.add(f.overdue());
        }
        for (Person person : people.list(sheetId)) {
            Figures now = figures(sheetId, person, today, cap, cuts);
            claimedAfter = claimedAfter.add(now.claimed());
            if (now.due() != null) duesAfter.add(now.due());
            overduesAfter.add(now.overdue());
            Figures was = before.get(person.id());
            // a due-total that crosses the alert threshold from at or below it (or none) to above it
            if (threshold != null && now.due() != null && now.due().compareTo(threshold) > 0
                    && (was == null || was.due() == null || was.due().compareTo(threshold) <= 0)) {
                alerts.add("ALERT sheet=" + sheetId + " by=" + user + " name=" + person.name() + " due-total="
                        + now.due().toPlainString());
            }
            if (!always && was != null && was.claimed().compareTo(now.claimed()) == 0 && Objects.equals(was.due(), now.due())
                    && was.overdue().compareTo(now.overdue()) == 0) {
                continue;
            }
            audit.record("ROLLUP sheet=" + sheetId + " by=" + user + " person=" + person.name() + " claimed="
                    + now.claimed().toPlainString() + " due-total=" + text(now.due()) + " overdue-total=" + now.overdue().toPlainString());
            if (was == null) {
                jdbc.update("INSERT INTO rollup (sheet_id, person_id, claimed, due_total, overdue_total) VALUES (?, ?, ?, ?, ?)",
                        sheetId, person.id(), now.claimed(), now.due(), now.overdue());
            } else {
                jdbc.update("UPDATE rollup SET claimed = ?, due_total = ?, overdue_total = ? WHERE sheet_id = ? AND person_id = ?",
                        now.claimed(), now.due(), now.overdue(), sheetId, person.id());
            }
        }
        BigDecimal dueBefore = trimmedSum(duesBefore), dueAfter = trimmedSum(duesAfter);
        BigDecimal overdueBefore = trimmedSum(overduesBefore), overdueAfter = trimmedSum(overduesAfter);
        if (always || claimedBefore.compareTo(claimedAfter) != 0 || dueBefore.compareTo(dueAfter) != 0
                || overdueBefore.compareTo(overdueAfter) != 0) {
            audit.record("TOTALS sheet=" + sheetId + " by=" + user + " claimed-total=" + claimedAfter.toPlainString()
                    + " due-total=" + dueAfter.toPlainString() + " overdue-total=" + overdueAfter.toPlainString());
        }
        alerts.forEach(audit::record);
    }

    /**
     * While the sheet's score log is on, writes one SCORE line per person, in list order, with their score
     * as it stands on the sheet's current today. Call it when the sheet's today is changed, before the
     * SNAPSHOT lines and before the change takes effect.
     */
    public void scores(String sheetId, String user) {
        if (!"on".equals(settings.setting(sheetId, SettingRepository.SCORE_LOG))) return;
        var today = people.today(sheetId);
        for (Person person : people.list(sheetId)) {
            audit.record("SCORE sheet=" + sheetId + " by=" + user + " name=" + person.name() + " score=" + score(sheetId, person, today));
        }
    }

    /**
     * The person's score on the date: the due of their settled claims that count and correct nothing divided by 100, minus 5
     * for every overdue claim of theirs that counts, rounded half to even to a whole number.
     */
    private String score(String sheetId, Person person, java.time.LocalDate today) {
        BigDecimal settled = BigDecimal.ZERO;
        int overdue = 0;
        for (Claim claim : claims.listOfPerson(sheetId, person.id())) {
            if (!claim.countsLive(person.liveHolds(today), today)) continue;
            BigDecimal figure = claims.due(claim);
            if (figure != null && claim.status() == net.officefloor.hq.app.claim.ClaimStatus.SETTLED
                    && claim.corrects() == null) settled = settled.add(figure);
            if (claim.status().isOpen() && claim.dueBy() != null && claims.overdueFrom(claim).isBefore(today)) overdue++;
        }
        return settled.divide(BigDecimal.valueOf(100)).subtract(BigDecimal.valueOf(5L * overdue))
                .setScale(0, java.math.RoundingMode.HALF_EVEN).toPlainString();
    }

    /**
     * Writes one SNAPSHOT line per person, in list order, with their due-total as it stands on the
     * sheet's current today. Call it when the sheet's today is changed (to the day moved to), before the
     * change takes effect.
     */
    public void snapshot(String sheetId, String user, java.time.LocalDate movedTo) {
        var today = people.today(sheetId);
        BigDecimal cap = anyCap(sheetId);
        Map<Long, BigDecimal> cuts = cutTotals(sheetId, cap);
        for (Person person : people.list(sheetId)) {
            BigDecimal due = figures(sheetId, person, today, cap, cuts).due();
            audit.record("SNAPSHOT sheet=" + sheetId + " by=" + user + " name=" + person.name() + " due-total=" + text(due));
            jdbc.update("INSERT INTO person_snapshot (sheet_id, person_id, left_on, due_total, moved_to) VALUES (?, ?, ?, ?, ?)",
                    sheetId, person.id(), today, due, movedTo);
        }
    }

    /**
     * Every person's snapshot lines, oldest first, as "<the day being left> <due-total>" (n/a for none):
     * all of them, or when an as-of date is given those for days before it left by a move to a today on or
     * before it (a move made later had not happened as the sheet stood then).
     */
    public Map<Long, List<String>> snapshots(String sheetId, java.time.LocalDate asOf) {
        Map<Long, List<String>> lines = new HashMap<>();
        jdbc.query("SELECT person_id, left_on, due_total FROM person_snapshot WHERE sheet_id = ?"
                + (asOf == null ? "" : " AND left_on < ? AND COALESCE(moved_to, left_on) <= ?") + " ORDER BY id", rs -> {
                    lines.computeIfAbsent(rs.getLong(1), k -> new ArrayList<>())
                            .add(rs.getDate(2).toLocalDate() + " " + text(money(rs.getBigDecimal(3))));
                }, asOf == null ? new Object[] { sheetId } : new Object[] { sheetId, asOf, asOf });
        return lines;
    }

    /**
     * Compares two snapshot dates: one line per person, in list order, "<name> <then> <now>", where then is
     * the due-total of the latest snapshot written when the sheet's today was changed away from the from-date
     * (empty when none) and now likewise for the to-date, or the person's due-total now when no to-date is
     * given. Each line is trimmed.
     */
    public List<String> compareSnapshots(String sheetId, java.time.LocalDate from, java.time.LocalDate to) {
        Map<Long, String> then = from == null ? Map.of() : snapshotsOn(sheetId, from);
        Map<Long, String> later = to == null ? null : snapshotsOn(sheetId, to);
        var today = people.today(sheetId);
        BigDecimal cap = anyCap(sheetId);
        Map<Long, BigDecimal> cuts = cutTotals(sheetId, cap);
        List<String> out = new ArrayList<>();
        for (Person person : people.list(sheetId)) {
            String now = later != null ? later.getOrDefault(person.id(), "")
                    : text(figures(sheetId, person, today, cap, cuts).due());
            out.add((person.name() + " " + then.getOrDefault(person.id(), "") + " " + now).stripTrailing());
        }
        return out;
    }

    /** Each person's due-total in the latest snapshot written when the sheet's today left the date. */
    private Map<Long, String> snapshotsOn(String sheetId, java.time.LocalDate date) {
        Map<Long, String> out = new HashMap<>();
        jdbc.query("SELECT person_id, due_total FROM person_snapshot WHERE sheet_id = ? AND left_on = ? ORDER BY id",
                (org.springframework.jdbc.core.RowCallbackHandler) rs -> out.put(rs.getLong(1), text(money(rs.getBigDecimal(2)))),
                sheetId, date);
        return out;
    }

    /** Each person's cut total on the sheet's today, by person id; only worked out while the sheet has a cap recorded. */
    private Map<Long, BigDecimal> cutTotals(String sheetId, BigDecimal cap) {
        return cap == null ? Map.of() : pools.cutTotals(sheetId, null);
    }

    /** A stand-in marking that the sheet has a cap recorded on some date (each person's own is worked out from their claims). */
    private BigDecimal anyCap(String sheetId) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM sheet_setting_dated WHERE sheet_id = ? AND setting_key = ?"
                + " AND setting_value IS NOT NULL AND setting_value <> ''", Integer.class, sheetId, SettingRepository.CAP);
        return n != null && n > 0 ? BigDecimal.ZERO : null;
    }

    /**
     * The person's claimed, due-total and overdue-total figures on the date; the due-total held to the cap in
     * force on the date of their latest claim that counts (none without one) less their cut total (by person id).
     */
    private Figures figures(String sheetId, Person person, java.time.LocalDate today, BigDecimal cap,
            Map<Long, BigDecimal> cuts) {
        BigDecimal claimed = ZERO;
        BigDecimal due = ZERO;
        BigDecimal overdue = ZERO;
        boolean fixed = false;
        java.time.LocalDate latest = null;
        Map<Long, List<net.officefloor.hq.app.claim.ClaimShare>> shares = claims.sharesOf(sheetId, (java.time.LocalDate) null);
        for (Claim claim : claims.listOfPerson(sheetId, person.id())) {
            // a held claim (by the person's hold or its own) counts in every total; only a reached retirement takes it out
            if (claim.countsClaimed(Person.liveHolds(java.util.List.of(), person.retiredFrom(), today), today)
                    && claim.corrects() == null) claimed = claimed.add(claim.amount());
            if (!claim.countsLive(person.liveHolds(today), today)) continue;
            if (latest == null || claim.date().isAfter(latest)) latest = claim.date();
            BigDecimal figure = claims.due(claim);
            // the claim's own person counts its due less the parts of those holding a share of it
            if (figure != null) due = due.add(figure.subtract(claims.heldParts(claim, shares.get(claim.id()))));
            // overdue: open or pending with its due-by (plus its grade's grace) before the sheet's today
            if (figure != null && claim.status().isOpen() && claim.dueBy() != null && claims.overdueFrom(claim).isBefore(today)) {
                overdue = overdue.add(figure);
            }
            if (claim.settledDue() != null || (claim.bound() && claim.statedDue() != null)) fixed = true;
            // a claim priced under another grade, the one in force on its date, keeps its figure
            if (figure != null && !person.grade().equals(Person.gradeOn(person.grades(), claim.date()))) fixed = true;
            // a claim priced by a rate in force on its date, on or before today, keeps its figure after that rate ends
            if (figure != null && !claim.date().isAfter(today)) fixed = true;
        }
        // a holder's part of each claim shared with them that counts
        for (var entry : shares.entrySet()) {
            for (var share : entry.getValue()) {
                if (share.personId() != person.id()) continue;
                Claim claim = claims.find(sheetId, entry.getKey()).orElse(null);
                if (claim == null) continue;
                Person owner = people.find(sheetId, claim.personId()).orElse(null);
                if (owner == null || !claim.countsLive(owner.liveHolds(today), today)) continue;
                // their part at the rate of their own grade; none (0.00) when that grade has no rate
                BigDecimal part = claims.holderPart(claim, share);
                if (part == null) continue;
                due = due.add(part);
                fixed = true;
            }
        }
        return new Figures(claimed.setScale(2),
                fixed || people.hasRateOn(sheetId, person.grade(), today)
                        ? SettingRepository.capped(due.setScale(2), cap == null ? null : settings.capOn(sheetId, latest),
                                cuts.get(person.id())) : null,
                overdue.setScale(2));
    }

    /** The sum of the figures, leaving out the single highest and single lowest when there are three or more. */
    private static BigDecimal trimmedSum(List<BigDecimal> figures) {
        BigDecimal sum = ZERO;
        for (BigDecimal f : figures) sum = sum.add(f);
        if (figures.size() < 3) return sum;
        return sum.subtract(Collections.max(figures)).subtract(Collections.min(figures));
    }

    private static BigDecimal money(BigDecimal value) {
        return value == null ? null : value.setScale(2);
    }

    private static String text(BigDecimal value) {
        return value == null ? "n/a" : value.toPlainString();
    }
}
