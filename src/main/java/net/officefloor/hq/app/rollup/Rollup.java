package net.officefloor.hq.app.rollup;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.claim.Claim;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.rate.Rate;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.setting.SettingsRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/**
 * Works out a sheet's figures as the screen shows them (a person's unstated OPEN and PENDING claims dated within one of their holds count in none), and audits what a change moved: one ROLLUP line per
 * person whose claimed, due-total or overdue-total changed (people in the order they were added; a new person
 * counts as changed), then a TOTALS line when the sheet's claimed-total, due-total or overdue-total changed.
 */
@Service
public class Rollup {

    private final PersonRepository people;
    private final ClaimRepository claims;
    private final RateRepository rates;
    private final SettingsRepository settings;
    private final JdbcTemplate jdbc;
    private final Audit audit;

    public Rollup(PersonRepository people, ClaimRepository claims, RateRepository rates,
            SettingsRepository settings, JdbcTemplate jdbc, Audit audit) {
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
        List<Rate> rateList = rates.list(sheetId);
        long floor = settings.floor(sheetId);
        long latePct = settings.latePct(sheetId);
        LocalDate policy = settings.policyDate(sheetId, today);
        Long cap = settings.cap(sheetId);
        List<Claim> claimList = claims.list(sheetId);
        Map<Long, Figures.PersonFigures> byPerson = new LinkedHashMap<>();
        long claimedTotal = 0;
        long dueTotal = 0;
        long overdueTotal = 0;
        for (Person p : people.list(sheetId)) {
            long claimed = 0;
            long due = 0;
            long overdue = 0;
            boolean kept = false;
            for (Claim c : claimList) {
                if (c.personId() != p.id() || !p.countsLive(c)) continue;
                claimed += c.amountCents();
                boolean halfUp = c.roundsHalfUp(claimList, policy);
                Long live = Rate.inForce(rateList, p.gradeOn(c.date()), c.date())
                        .map(r -> Claim.liveDueCents(c.amountCents(), r.basisPoints(), floor, halfUp)).orElse(null);
                Long figure = c.dueWithCharge(c.figure(live), today, latePct, halfUp);
                if (c.keepsFigure() || p.figuredAtEarlierGrade(c, live, today)) kept = true;
                due += figure == null ? 0 : figure;
                if (c.overdue(today)) overdue += figure == null ? 0 : figure;
            }
            Long personDue = net.officefloor.hq.app.setting.Cap.capped(
                    !kept && Rate.inForce(rateList, p.gradeOn(today), today).isEmpty() ? null : due, cap);
            byPerson.put(p.id(), new Figures.PersonFigures(p.name(), claimed, personDue, overdue));
            claimedTotal += claimed;
            dueTotal += personDue == null ? 0 : personDue;
            overdueTotal += overdue;
        }
        return new Figures(byPerson, claimedTotal, dueTotal, overdueTotal);
    }

    /**
     * The due-total in cents of the counted claims (OPEN, PENDING and SETTLED; not unstated OPEN or PENDING ones dated within a hold of their person) dated from..to (inclusive): each claim's
     * figure — its settled due, else its stated figure, else its live due at its person's grade's rate in force
     * on its date (a claim with no figure adds nothing) — with its late charge on the sheet's today on top.
     */
    public long periodDue(String sheetId, LocalDate from, LocalDate to) {
        return periodDueByPerson(sheetId, from, to).values().stream().mapToLong(Long::longValue).sum();
    }

    /**
     * Each person's due-total in cents for the dates from..to (inclusive), by person id in the order they were
     * added (0 with nothing that counts): the figures of their counted claims dated in it, as for {@link #periodDue}.
     */
    public Map<Long, Long> periodDueByPerson(String sheetId, LocalDate from, LocalDate to) {
        List<Rate> rateList = rates.list(sheetId);
        long floor = settings.floor(sheetId);
        long latePct = settings.latePct(sheetId);
        List<LocalDate> todays = jdbc.query("SELECT today FROM sheet WHERE id = ?",
                (rs, i) -> rs.getDate(1).toLocalDate(), sheetId);
        LocalDate today = todays.isEmpty() ? LocalDate.now() : todays.get(0);
        LocalDate policy = settings.policyDate(sheetId, today);
        Map<Long, Person> byId = new LinkedHashMap<>();
        for (Person p : people.list(sheetId)) byId.put(p.id(), p);
        Map<Long, Long> out = new LinkedHashMap<>();
        for (Long id : byId.keySet()) out.put(id, 0L);
        List<Claim> claimList = claims.list(sheetId);
        for (Claim c : claimList) {
            if (!c.counts() || c.date().isBefore(from) || c.date().isAfter(to)) continue;
            Person p = byId.get(c.personId());
            if (p == null || !p.countsLive(c)) continue;
            boolean halfUp = c.roundsHalfUp(claimList, policy);
            Long live = Rate.inForce(rateList, p.gradeOn(c.date()), c.date())
                    .map(r -> Claim.liveDueCents(c.amountCents(), r.basisPoints(), floor, halfUp)).orElse(null);
            Long figure = c.dueWithCharge(c.figure(live), today, latePct, halfUp);
            out.merge(p.id(), figure == null ? 0 : figure, Long::sum);
        }
        return out;
    }

    /** Audits the figures that moved on the sheet since {@code before}, by the user. */
    public void record(String sheetId, String user, Figures before) {
        Figures after = figures(sheetId);
        boolean moved = false;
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
    }
}
