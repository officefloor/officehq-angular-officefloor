package net.officefloor.hq.app.statement;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.claim.ClaimResponse;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.pool.PoolCuts;
import net.officefloor.hq.app.pool.PoolRepository;
import net.officefloor.hq.app.person.PersonResponse;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.settings.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import org.springframework.stereotype.Service;

/**
 * The figures of a sheet as the screen shows them — each person's claimed and due-total, and the
 * sheet's claimed-total and due-total — taken before a change so that, after the change's own audit
 * lines, a ROLLUP line is written for each person whose figures moved (in the order they were added)
 * and a TOTALS line when the sheet's totals moved. Each person's overdue-total (the due of their open
 * claims that count, past their due-by) and the sheet's are among those figures.
 */
@Service
public class Rollup {

    /**
     * A person's figures: claimed, due-total ("n/a" when none) and overdue-total, and their score (the due of their
     * SETTLED claims that count and correct nothing, divided by 100, minus 5 per overdue claim that counts, rounded half to even).
     */
    record Figures(String name, String claimed, String dueTotal, String overdueTotal, String score, int overdueCount,
            String settledTotal, String openTotal, String cutTotal) {
    }

    /** The figures of every person on a sheet, by id in the order they were added, and the sheet's totals. */
    public record Snapshot(Map<Long, Figures> people, String claimedTotal, String dueTotal, String overdueTotal) {
    }

    private final SheetRepository sheets;
    private final PersonRepository people;
    private final ClaimRepository claims;
    private final RateRepository rates;
    private final Audit audit;
    private final SettingsRepository settings;
    private final PoolRepository pools;

    public Rollup(SheetRepository sheets, PersonRepository people, ClaimRepository claims, RateRepository rates,
            Audit audit, SettingsRepository settings, PoolRepository pools) {
        this.pools = pools;
        this.settings = settings;
        this.sheets = sheets;
        this.people = people;
        this.claims = claims;
        this.rates = rates;
        this.audit = audit;
    }

    /** The sheet's figures as stored now. */
    public Snapshot take(String sheetId) {
        String today = sheets.today(sheetId).map(Object::toString).orElse(null);
        Dues dues = new Dues(rates.effective(sheetId), settings.floors(sheetId), settings.late(sheetId, sheets.today(sheetId).orElse(null)), claims.numberDates(sheetId));
        java.util.function.Function<String, BigDecimal> caps = settings.caps(sheetId);
        List<ClaimResponse> all = claims.list(sheetId);
        Map<Long, Figures> figures = new LinkedHashMap<>();
        BigDecimal claimedTotal = BigDecimal.ZERO.setScale(2);
        List<BigDecimal> dueFigures = new ArrayList<>();
        List<BigDecimal> overdueFigures = new ArrayList<>();
        List<PersonResponse> everyone = people.list(sheetId);
        Map<Long, BigDecimal> parts = Dues.shareParts(all, everyone, dues, today);
        Map<Long, BigDecimal> settledParts = Dues.shareParts(all, everyone, dues, today,
                c -> "SETTLED".equals(c.status()));
        Map<Long, BigDecimal> openParts = Dues.shareParts(all, everyone, dues, today, Dues::open);
        // each person's cut total; the cap covers each person's due-total plus their cut total
        Map<Long, BigDecimal> cuts = PoolCuts.personTotals(pools.list(sheetId), everyone,
                settings.pot(sheetId).orElse(null), today);
        for (PersonResponse p : everyone) {
            List<ClaimResponse> mine = new ArrayList<>();
            BigDecimal claimed = BigDecimal.ZERO.setScale(2);
            BigDecimal overdue = BigDecimal.ZERO.setScale(2);
            BigDecimal settled = BigDecimal.ZERO.setScale(2);
            BigDecimal settledTotal = settledParts.getOrDefault(p.id(), BigDecimal.ZERO).setScale(2);
            BigDecimal openTotal = openParts.getOrDefault(p.id(), BigDecimal.ZERO).setScale(2);
            int overdueCount = 0;
            boolean retired = p.retiredFrom() != null && today != null && today.compareTo(p.retiredFrom()) >= 0;
            for (ClaimResponse c : all) {
                if (c.personId() != p.id()) {
                    continue;
                }
                // a held claim (or a held person's) counts in every total; but once the sheet's today
                // reaches the person's retirement date, their open, unbound claims leave claimed too
                if (Dues.claimedLive(c) && c.corrects() == null // a correction is not part of claimed
                        && !(retired && Dues.open(c) && !c.stated())) {
                    claimed = claimed.add(new BigDecimal(c.amount()));
                }
                if (Dues.live(c, p.liveHolds(today))) {
                    mine.add(c);
                    if ("SETTLED".equals(c.status()) || Dues.open(c)) { // the settled- and open-totals
                        BigDecimal d = dues.due(c, p.grades());
                        if (d != null) {
                            if (Dues.open(c)) {
                                openTotal = openTotal.add(d);
                            } else {
                                settledTotal = settledTotal.add(d);
                            }
                        }
                    }
                    if ("SETTLED".equals(c.status()) && c.corrects() == null) { // a correction is not scored
                        BigDecimal d = dues.due(c, p.grades());
                        if (d != null) {
                            settled = settled.add(d);
                        }
                    }
                    if (today != null && dues.overdue(c, p.grades(), today)) {
                        overdueCount++;
                        BigDecimal d = dues.due(c, p.grades());
                        if (d != null) {
                            overdue = overdue.add(d);
                        }
                    }
                }
            }
            BigDecimal due = null;
            if (today != null) {
                BigDecimal sum = dues.dueTotal(mine, p.grades(), today);
                BigDecimal part = parts.get(p.id());
                if (part != null) { // the parts of shared claims: a holder's added, the claim's own person's taken off
                    sum = (sum == null ? BigDecimal.ZERO.setScale(2) : sum).add(part);
                }
                // the cap in force on the date of the person's latest claim that counts
                BigDecimal cap = caps.apply(Dues.capDate(mine, today));
                due = Dues.capped(sum, cap, cuts.getOrDefault(p.id(), BigDecimal.ZERO));
            }
            claimedTotal = claimedTotal.add(claimed);
            overdueFigures.add(overdue);
            if (due != null) {
                dueFigures.add(due);
            }
            figures.put(p.id(), new Figures(p.name(), claimed.toPlainString(),
                    due == null ? "n/a" : due.toPlainString(), overdue.toPlainString(),
                    score(settled, overdueCount), overdueCount, settledTotal.toPlainString(),
                    openTotal.toPlainString(),
                    cuts.getOrDefault(p.id(), BigDecimal.ZERO).setScale(2).toPlainString()));
        }
        return new Snapshot(figures, claimedTotal.toPlainString(), trimmedSum(dueFigures).toPlainString(),
                trimmedSum(overdueFigures).toPlainString());
    }

    /** A score: the settled figures divided by 100, minus 5 per overdue claim, rounded half to even. */
    static String score(BigDecimal settled, int overdueCount) {
        return settled.divide(BigDecimal.valueOf(100)).subtract(BigDecimal.valueOf(5L * overdueCount))
                .setScale(0, java.math.RoundingMode.HALF_EVEN).toPlainString();
    }

    /**
     * Record each person's score as it stands in {@code snapshot} on the day being left, one SCORE line per person in
     * list order.
     */
    public void scores(String sheetId, String user, Snapshot snapshot) {
        for (Figures f : snapshot.people().values()) {
            audit.change("SCORE", sheetId, user, "name=" + f.name(), "score=" + f.score());
        }
    }

    /** The figures added up, leaving out the single highest and lowest when there are three or more. */
    static BigDecimal trimmedSum(List<BigDecimal> figures) {
        BigDecimal sum = BigDecimal.ZERO.setScale(2);
        for (BigDecimal f : figures) {
            sum = sum.add(f);
        }
        if (figures.size() >= 3) {
            sum = sum.subtract(java.util.Collections.max(figures)).subtract(java.util.Collections.min(figures));
        }
        return sum.setScale(2);
    }

    /**
     * Record each person's due-total as it stands in {@code snapshot} on the day being left, one SNAPSHOT line per
     * person in list order, each kept as one of the person's snapshot lines.
     */
    public void snapshot(String sheetId, String user, java.time.LocalDate day, Snapshot snapshot) {
        for (Map.Entry<Long, Figures> e : snapshot.people().entrySet()) {
            Figures f = e.getValue();
            people.addSnapshot(sheetId, e.getKey(), day, f.dueTotal());
            audit.change("SNAPSHOT", sheetId, user, "name=" + f.name(), "due-total=" + f.dueTotal());
        }
    }

    /** Record every person's figures and the sheet's totals as they stand now, by the given user. */
    public void recordAll(String sheetId, String user) {
        Snapshot now = take(sheetId);
        for (Figures f : now.people().values()) {
            audit.change("ROLLUP", sheetId, user, "person=" + f.name(), "claimed=" + f.claimed(),
                    "due-total=" + f.dueTotal(), "overdue-total=" + f.overdueTotal());
        }
        audit.change("TOTALS", sheetId, user, "claimed-total=" + now.claimedTotal(),
                "due-total=" + now.dueTotal(), "overdue-total=" + now.overdueTotal());
    }

    /** Record the figures that moved since {@code before}, by the given user. */
    public void record(String sheetId, String user, Snapshot before) {
        Snapshot after = take(sheetId);
        for (Map.Entry<Long, Figures> e : after.people().entrySet()) {
            Figures now = e.getValue();
            Figures was = before.people().get(e.getKey());
            if (was == null || !was.claimed().equals(now.claimed()) || !was.dueTotal().equals(now.dueTotal())
                    || !was.overdueTotal().equals(now.overdueTotal())) {
                audit.change("ROLLUP", sheetId, user, "person=" + now.name(), "claimed=" + now.claimed(),
                        "due-total=" + now.dueTotal(), "overdue-total=" + now.overdueTotal());
            }
        }
        if (!Objects.equals(before.claimedTotal(), after.claimedTotal())
                || !Objects.equals(before.dueTotal(), after.dueTotal())
                || !Objects.equals(before.overdueTotal(), after.overdueTotal())) {
            audit.change("TOTALS", sheetId, user, "claimed-total=" + after.claimedTotal(),
                    "due-total=" + after.dueTotal(), "overdue-total=" + after.overdueTotal());
        }
        alerts(sheetId, user, before, after);
    }

    /**
     * After a change's rollup lines: an ALERT line, in list order, for each person whose due-total went
     * from at or below the sheet's alert threshold (or no due-total) to above it. None while the threshold is off.
     */
    private void alerts(String sheetId, String user, Snapshot before, Snapshot after) {
        BigDecimal threshold = settings.alertThreshold(sheetId).orElse(null);
        if (threshold == null) {
            return;
        }
        for (Map.Entry<Long, Figures> e : after.people().entrySet()) {
            Figures now = e.getValue();
            Figures was = before.people().get(e.getKey());
            if (above(now.dueTotal(), threshold) && (was == null || !above(was.dueTotal(), threshold))) {
                audit.change("ALERT", sheetId, user, "name=" + now.name(), "due-total=" + now.dueTotal());
            }
        }
    }

    /** Whether a due-total ("n/a" when none) is above the threshold. */
    private static boolean above(String dueTotal, BigDecimal threshold) {
        return !"n/a".equals(dueTotal) && new BigDecimal(dueTotal).compareTo(threshold) > 0;
    }
}
