package net.officefloor.hq.app.period;

import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/** Make one period per calendar month from the from-date's month to the to-date's month, each from
 *  the first to the last day of its month and named yyyy-mm. A month whose name is already a period,
 *  or whose days overlap a period of the sheet, is left out; the others are made, each written as
 *  PERIOD_ADDED in month order. On an archived sheet or for a viewer, like a bulk action, nothing is made
 *  (0) and nothing written. */
public class GeneratePeriods {

    public void generate(@Val GeneratePeriodsInput input, @Val Sheet sheet, PeriodRepository repository, Audit audit,
            HttpServletRequest http, net.officefloor.hq.app.setting.SheetRoleRepository roles,
            Out<GeneratePeriodsResult> resultOut) throws InvalidPeriodException {
        if (sheet.isArchived() || net.officefloor.hq.app.setting.SheetRole.VIEWER
                .equals(roles.roleOf(sheet.getId(), Audit.user(http)))) {
            resultOut.set(new GeneratePeriodsResult(0)); // like a bulk action: nothing made, nothing written
            return;
        }
        LocalDate from = input.from() != null ? input.from() : sheet.getToday();
        LocalDate to = input.to() != null ? input.to() : from;
        if (to.isBefore(from)) {
            throw new InvalidPeriodException("The to-date must be on or after the from-date.");
        }
        repository.lockSheet(sheet.getId());
        List<Period> periods = new ArrayList<>(repository.findBySheetIdOrderByFromAsc(sheet.getId()));
        List<Period> made = new ArrayList<>();
        for (YearMonth m = YearMonth.from(from); !m.isAfter(YearMonth.from(to)); m = m.plusMonths(1)) {
            String name = m.toString();
            LocalDate start = m.atDay(1);
            LocalDate end = m.atEndOfMonth();
            boolean taken = periods.stream().anyMatch(p -> p.getName().equals(name) || p.overlaps(start, end));
            if (taken) {
                continue;
            }
            Period period = repository.save(new Period(sheet.getId(), name, start, end));
            periods.add(period);
            made.add(period);
        }
        repository.flush(); // a refused write fails here, before anything is audited
        String user = Audit.user(http);
        for (Period p : made) {
            audit.change("PERIOD_ADDED", sheet.getId(), user, "period=" + p.getName(), "from=" + p.getFrom(),
                    "to=" + p.getTo());
        }
        resultOut.set(new GeneratePeriodsResult(made.size(), made.stream().map(Period::getId).toList()));
    }
}
