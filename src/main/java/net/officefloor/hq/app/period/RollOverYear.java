package net.officefloor.hq.app.period;

import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.claim.Claim;
import net.officefloor.hq.app.opening.OpeningRepository;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/**
 * Rolls a fiscal year over, by a steward only: refused, writing nothing, when the year has no periods (a period
 * belongs to the fiscal year its from-date falls in). Generates the next fiscal year's twelve monthly periods as the
 * fiscal year generator does; then, for each person (in list order) with an open figure at the end of the old year's
 * last period (see {@link Rollup#openAtEndByPerson}), adds it to their carried figure for the new year's first period
 * (OPENING_SET); then audits ROLLOVER fy=FY&lt;old year&gt; periods=&lt;made&gt;. The periods made go on.
 */
public class RollOverYear {
    public List<Period> roll(@Val FiscalYear year, @Val Sheet sheet, SettingsRepository settings,
            PeriodRepository periods, PersonRepository people, OpeningRepository openings, Rollup rollup,
            HttpServletRequest http, Audit audit) throws InvalidPeriodException {
        String user = AuditLine.user(http);
        if (!"steward".equals(settings.role(sheet.id(), user))) {
            throw new InvalidPeriodException("Only a steward may roll the year over.");
        }
        int startMonth = settings.fiscalStartMonth(sheet.id());
        LocalDate oldFrom = LocalDate.of(year.year(), startMonth, 1);
        LocalDate oldTo = oldFrom.plusYears(1).minusDays(1);
        List<Period> oldPeriods = periods.list(sheet.id()).stream()
                .filter(p -> !p.from().isBefore(oldFrom) && !p.from().isAfter(oldTo)).toList();
        if (oldPeriods.isEmpty()) {
            throw new InvalidPeriodException("FY" + year.year() + " has no periods to roll over.");
        }
        LocalDate lastEnd = oldPeriods.stream().map(Period::to).max(LocalDate::compareTo).get();
        Map<Long, Long> open = rollup.openAtEndByPerson(sheet.id(),
                oldPeriods.stream().map(p -> new LocalDate[] { p.from(), p.to() }).toList(), lastEnd);

        LocalDate newFrom = oldFrom.plusYears(1);
        LocalDate newTo = newFrom.plusYears(1).minusDays(1);
        List<Period> made = new GeneratePeriods().generate(new ValidGeneratePeriods(newFrom, newTo), sheet, periods,
                http, audit);

        Period first = periods.list(sheet.id()).stream()
                .filter(p -> !p.from().isBefore(newFrom) && !p.from().isAfter(newTo))
                .min((a, b) -> a.from().compareTo(b.from())).orElse(null);
        if (first != null) {
            for (Person person : people.list(sheet.id())) {
                long cents = open.getOrDefault(person.id(), 0L);
                if (cents <= 0) continue;
                openings.add(sheet.id(), person.id(), first.id(), cents);
                audit.record(AuditLine.of("OPENING_SET", sheet.id(), user, "name=" + person.name(),
                        "period=" + first.name(), "amount=" + Claim.money(cents)));
            }
        }
        audit.record(AuditLine.of("ROLLOVER", sheet.id(), user, "fy=FY" + year.year(), "periods=" + made.size()));
        return made;
    }
}
