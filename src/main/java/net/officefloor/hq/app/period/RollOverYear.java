package net.officefloor.hq.app.period;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.claim.ClaimResponse;
import net.officefloor.hq.app.person.GradeFrom;
import net.officefloor.hq.app.person.HoldFrom;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.person.PersonResponse;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.settings.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetNotFoundException;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.hq.app.statement.Dues;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Roll a fiscal year over, by a steward only: the next fiscal year's twelve months are generated as the fiscal
 * year generator does, and each person's open figure at the end of the old year's last period is added to their
 * opening balance for the new year's first period (OPENING_SET); then ROLLOVER fy=FY<old> periods=<made>.
 * Then every period of the old fiscal year still open is soft-closed, in start-date order (PERIOD_SOFT_CLOSED).
 * A repeat rollover of the fiscal year last rolled over (not undone) adds no openings again. A year with no periods
 * on the sheet is refused.
 */
public class RollOverYear {
    public void rollover(@PathVariable("sheetId") String sheetId, @Val ValidRollover request, SheetRepository sheets,
            PeriodRepository periods, PersonRepository people, ClaimRepository claims, RateRepository rates,
            SettingsRepository settings, RolloverRepository rollovers, Audit audit, Out<PeriodsGenerated> result)
            throws SheetNotFoundException, InvalidPeriodException {
        String id = sheetId.trim();
        LocalDate today = sheets.today(id).orElseThrow(() -> new SheetNotFoundException(id));
        String user = request.user();
        String role = settings.roleOf(id, user);
        if (!SettingsRepository.STEWARD.equals(role)) {
            throw new InvalidPeriodException(
                    "Your role (" + role + ") may not roll a year over on this sheet; only a steward may.");
        }
        periods.lockSheet(id);
        LocalDate[] oldFy = GeneratePeriods.fiscalYear(id, request.year(), settings);
        String oldFrom = oldFy[0].toString();
        String oldTo = oldFy[1].toString();
        List<PeriodResponse> all = periods.list(id);
        List<PeriodResponse> oldPeriods = all.stream()
                .filter(p -> p.from().compareTo(oldFrom) >= 0 && p.from().compareTo(oldTo) <= 0).toList();
        if (oldPeriods.isEmpty()) {
            throw new InvalidPeriodException("FY" + request.year() + " has no periods to roll over.");
        }
        String end = oldPeriods.stream().map(PeriodResponse::to).max(Comparator.naturalOrder()).orElseThrow();

        // each person's open figure at the end of the old year's last period: the due of their claims that count,
        // whose due-by falls in a period of the old year, OPEN or PENDING at that period's end
        List<PersonResponse> persons = people.list(id);
        Map<Long, List<GradeFrom>> grades = new HashMap<>();
        Map<Long, List<HoldFrom>> held = new HashMap<>();
        Map<Long, BigDecimal> open = new LinkedHashMap<>();
        for (PersonResponse p : persons) {
            grades.put(p.id(), p.grades());
            held.put(p.id(), p.liveHolds(today.toString()));
            open.put(p.id(), BigDecimal.ZERO.setScale(2));
        }
        Dues dues = new Dues(rates.effective(id), settings.floors(id), settings.late(id, today), claims.numberDates(id));
        for (ClaimResponse c : claims.list(id)) {
            List<GradeFrom> grade = grades.get(c.personId());
            if (grade == null) {
                continue;
            }
            boolean inOldYear = oldPeriods.stream()
                    .anyMatch(q -> q.from().compareTo(c.dueBy()) <= 0 && c.dueBy().compareTo(q.to()) <= 0);
            if (!inOldYear) {
                continue;
            }
            String status = Dues.statusAt(c, end);
            if (!"OPEN".equals(status) && !"PENDING".equals(status)) {
                continue;
            }
            if (!Dues.liveAt(c, held.get(c.personId()), end)) {
                continue;
            }
            BigDecimal d = dues.due(c, grade);
            if (d != null) {
                open.merge(c.personId(), d, BigDecimal::add);
            }
        }

        // the next fiscal year's twelve months, as the fiscal year generator makes them
        LocalDate[] newFy = GeneratePeriods.fiscalYear(id, request.year() + 1, settings);
        java.util.Set<String> before = new java.util.HashSet<>();
        for (PeriodResponse p : periods.list(id)) {
            before.add(p.name().toLowerCase(java.util.Locale.ROOT));
        }
        // a repeat rollover of the fiscal year last rolled over (and not undone) does not add its openings again
        boolean repeat = rollovers.last(id).map(r -> r.fy() == request.year()).orElse(false);
        int made = GeneratePeriods.months(id, user, newFy[0], newFy[1], periods, audit);
        rollovers.record(id, user, today, request.year());
        rollovers.periods(id, periods.list(id).stream().map(PeriodResponse::name)
                .filter(n -> !before.contains(n.toLowerCase(java.util.Locale.ROOT))).toList());
        String newFrom = newFy[0].toString();
        String newTo = newFy[1].toString();
        PeriodResponse first = periods.list(id).stream()
                .filter(p -> p.from().compareTo(newFrom) >= 0 && p.from().compareTo(newTo) <= 0)
                .min(Comparator.comparing(PeriodResponse::from)).orElse(null);
        if (first != null && !repeat) {
            for (PersonResponse p : persons) {
                BigDecimal amount = open.get(p.id());
                if (amount == null || amount.signum() == 0) {
                    continue;
                }
                periods.addOpening(id, first.name(), p.id(), amount);
                rollovers.opening(id, first.name(), p.id(), amount);
                audit.change("OPENING_SET", id, user, "name=" + p.name(), "period=" + first.name(),
                        "amount=" + amount.setScale(2).toPlainString());
            }
        }
        audit.change("ROLLOVER", id, user, "fy=FY" + request.year(), "periods=" + made);
        // every period of the old fiscal year still open is soft-closed, in start-date order, as a soft close would
        for (PeriodResponse p : oldPeriods.stream().sorted(Comparator.comparing(PeriodResponse::from)).toList()) {
            PeriodResponse current = periods.lockByName(id, p.name()).orElse(null);
            if (current == null || current.fixed()) {
                continue;
            }
            PeriodClosing.fix(id, current, user, false, true, sheets, periods, people, claims, rates, settings, audit);
        }
        result.set(new PeriodsGenerated(made, periods.list(id)));
    }
}
