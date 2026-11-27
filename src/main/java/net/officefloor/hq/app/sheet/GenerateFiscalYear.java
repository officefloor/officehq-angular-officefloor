package net.officefloor.hq.app.sheet;

import java.time.YearMonth;
import net.officefloor.hq.app.Audit;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * Generate the twelve monthly periods of a fiscal year (FY<yyyy>: from the sheet's fiscal year start month of that
 * year), exactly as the period generator does: a month whose name is taken or whose days overlap a period is left
 * out. A year that is not four digits is refused and nothing changes. Responds with the sheet and how many were made.
 */
public class GenerateFiscalYear {
    public void generate(@PathVariable("sheetId") String sheetId, @RequestBody GenerateFiscalYearRequest request,
            @RequestHeader(name = "X-User", required = false) String user, SheetStore store, Audit audit,
            ObjectResponse<GeneratePeriodsResponse> response) throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        Viewers.refuse(id, user, store);
        Archives.refuse(id, store);
        String text = request == null || request.year() == null ? "" : request.year().trim();
        if (!text.matches("\\d{4}") || Integer.parseInt(text) < 1) {
            throw new InvalidSheetException("The fiscal year must be a year (yyyy).");
        }
        store.ensure(id);
        YearMonth first = FiscalYears.first(Integer.parseInt(text), store.fiscalStartMonth(id));
        int made = GeneratePeriods.make(id, user, store, audit, first, first.plusMonths(11));
        response.send(new GeneratePeriodsResponse(SheetResponse.of(id, store), made));
    }
}
