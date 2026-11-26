package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import java.time.YearMonth;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.HttpHeaderParameter;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Makes one period per calendar month from the from-date's month to the to-date's month, each running from the
 * first to the last day of its month and named yyyy-mm. A month whose name is already a period, or whose days
 * overlap a period of the sheet, is left out; the others are still made, each audited as PERIOD_ADDED. The sheet's
 * row is locked first so two users generating at once cannot both pass the checks.
 */
public class ApplyGeneratePeriods {
    public void apply(@PathVariable("sheetId") String sheetId, @Val ValidGeneratePeriods request,
            @HttpHeaderParameter(SheetAudit.USER_HEADER) String user, SheetAudit audit, SheetRepository repository,
            Out<GeneratePeriodsResult> result) throws InvalidSheetIdException, InvalidPeriodException {
        String id = SheetIds.valid(sheetId);
        repository.ensure(id);
        repository.lockSheet(id);
        LocalDate fromDate = request.from() != null ? request.from() : repository.today(id);
        if (request.to().isBefore(fromDate)) {
            throw new InvalidPeriodException("The to-date must not be before the from-date");
        }
        int made = generate(id, fromDate, request.to(), user, audit, repository);
        result.set(new GeneratePeriodsResult(repository.find(id), made));
    }

    /** Makes the monthly periods from the from-date's month to the to-date's month: how many were made. */
    static int generate(String id, LocalDate fromDate, LocalDate toDate, String user, SheetAudit audit,
            SheetRepository repository) {
        return generate(id, fromDate, toDate, user, audit, repository, new java.util.ArrayList<>());
    }

    /** As above, adding the name of each period made to the list. */
    static int generate(String id, LocalDate fromDate, LocalDate toDate, String user, SheetAudit audit,
            SheetRepository repository, java.util.List<String> names) {
        int made = 0;
        YearMonth last = YearMonth.from(toDate);
        for (YearMonth m = YearMonth.from(fromDate); !m.isAfter(last); m = m.plusMonths(1)) {
            String name = m.toString(); // yyyy-MM
            LocalDate from = m.atDay(1);
            LocalDate to = m.atEndOfMonth();
            if (repository.periodNameInUse(id, name) || repository.overlappingPeriod(id, from, to) != null) {
                continue;
            }
            repository.addPeriod(id, name, from, to, null);
            audit.periodAdded(id, user, name, from, to, null);
            names.add(name);
            made++;
        }
        return made;
    }
}
