package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import java.time.YearMonth;
import net.officefloor.hq.app.Audit;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * Generate one period per calendar month from the from-date's month to the to-date's month, each running from the
 * first to the last day of its month and named yyyy-mm. A month whose name is taken or whose days overlap a period
 * on the sheet is left out; the others are still made, each audited as PERIOD_ADDED. A to-date before the
 * from-date is refused and nothing changes. Responds with the sheet and how many were made.
 */
public class GeneratePeriods {
    public void generate(@PathVariable("sheetId") String sheetId, @RequestBody GeneratePeriodsRequest request,
            @RequestHeader(name = "X-User", required = false) String user, SheetStore store, Audit audit,
            ObjectResponse<GeneratePeriodsResponse> response) throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        if (Viewers.is(id, user, store)) {
            // a viewer's generate goes through as a bulk action does: nothing made, nothing written
            response.send(new GeneratePeriodsResponse(SheetResponse.of(id, store), 0));
            return;
        }
        Archives.refuse(id, store);
        store.ensure(id);
        LocalDate from = dateOrToday(request == null ? null : request.from(), "from", id, store);
        LocalDate to = dateOrToday(request == null ? null : request.to(), "to", id, store);
        if (to.isBefore(from)) {
            throw new InvalidSheetException("The to-date must be on or after the from-date.");
        }
        int made = make(id, user, store, audit, YearMonth.from(from), YearMonth.from(to));
        response.send(new GeneratePeriodsResponse(SheetResponse.of(id, store), made));
    }

    /**
     * Make one period per calendar month from {@code first} to {@code last}, leaving out a month whose name is taken
     * or whose days overlap a period; each made is audited as PERIOD_ADDED. Returns how many were made.
     */
    static int make(String id, String user, SheetStore store, Audit audit, YearMonth first, YearMonth last) {
        int made = 0;
        for (YearMonth m = first; !m.isAfter(last); m = m.plusMonths(1)) {
            if (makeOne(id, user, store, audit, m.toString(), m.atDay(1), m.atEndOfMonth())) {
                made++;
            }
        }
        return made;
    }

    /**
     * Make one period as the period form adds it (no cap), audited as PERIOD_ADDED; a name that is taken or days
     * that overlap a period leave it out. Returns whether it was made.
     */
    static boolean makeOne(String id, String user, SheetStore store, Audit audit, String name, LocalDate start,
            LocalDate end) {
        Rollup before = Rollup.of(id, store);
        try {
            store.addPeriod(id, name, start, end);
        } catch (InvalidSheetException taken) {
            return false;
        }
        audit.record(AuditLines.line("PERIOD_ADDED", id, user, "period=" + name, "from=" + start, "to=" + end));
        Rollup.record(before, id, user, store, audit);
        return true;
    }

    private static LocalDate dateOrToday(String value, String what, String id, SheetStore store)
            throws InvalidSheetException {
        return value == null || value.isBlank() ? store.today(id) : Periods.date(value, what);
    }
}
