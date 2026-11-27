package net.officefloor.hq.app.sheet;

import java.time.YearMonth;
import net.officefloor.hq.app.Audit;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * Generate the four calendar quarters of a year as periods named yyyy-Q1 to yyyy-Q4, each as the period form adds
 * it: a quarter whose name is taken or whose days overlap a period is left out. A year that is not four digits is
 * refused and nothing changes. Responds with the sheet and how many were made.
 */
public class GenerateQuarters {
    public void generate(@PathVariable("sheetId") String sheetId, @RequestBody GenerateQuartersRequest request,
            @RequestHeader(name = "X-User", required = false) String user, SheetStore store, Audit audit,
            ObjectResponse<GeneratePeriodsResponse> response) throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        Viewers.refuse(id, user, store);
        Archives.refuse(id, store);
        String text = request == null || request.year() == null ? "" : request.year().trim();
        if (!text.matches("\\d{4}") || Integer.parseInt(text) < 1) {
            throw new InvalidSheetException("The year must be a year (yyyy).");
        }
        store.ensure(id);
        int year = Integer.parseInt(text);
        int made = 0;
        for (int q = 1; q <= 4; q++) {
            YearMonth first = YearMonth.of(year, q * 3 - 2);
            YearMonth last = first.plusMonths(2);
            if (GeneratePeriods.makeOne(id, user, store, audit, text + "-Q" + q, first.atDay(1), last.atEndOfMonth())) {
                made++;
            }
        }
        response.send(new GeneratePeriodsResponse(SheetResponse.of(id, store), made));
    }
}
