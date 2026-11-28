package net.officefloor.hq.app.period;

import java.time.YearMonth;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Generate the twelve monthly periods of fiscal year FY&lt;yyyy&gt;: from the sheet's fiscal start month
 * of that year, exactly as the period generator makes them (a month whose name is taken or whose days
 * overlap a period is left out). A year that is not four digits is refused and writes nothing.
 */
public class GenerateFiscalYear {
    public void generate(@PathVariable("sheetId") String sheetId, @RequestBody GenerateFiscalYearRequest request,
            SheetRepository sheets, PeriodRepository periods, Audit audit, SettingRepository settings,
            ObjectResponse<GeneratePeriodsResponse> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        String by = SheetIds.user(request == null ? null : request.by());
        settings.refuseViewer(id, by);
        if (sheets.today(id) == null) throw new InvalidSheetException("Load the sheet first.");
        String raw = request.year() == null ? "" : request.year().trim();
        if (!raw.matches("\\d{4}")) throw new InvalidSheetException("Enter the fiscal year as yyyy.");
        YearMonth first = YearMonth.of(Integer.parseInt(raw), settings.fiscalStartMonth(id));
        List<PeriodResponse> made = GeneratePeriods.makeMonths(id, by, first, first.plusMonths(11), periods, audit);
        response.send(new GeneratePeriodsResponse(made.size(), made));
    }
}
