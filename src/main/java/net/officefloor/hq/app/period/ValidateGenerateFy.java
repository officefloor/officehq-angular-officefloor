package net.officefloor.hq.app.period;

import java.time.LocalDate;
import java.time.YearMonth;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Validate a generate of a fiscal year's periods: the fiscal year FY&lt;yyyy&gt; starts on the first day of the
 * sheet's fiscal start month in that year and runs twelve months, so it is generated as the from-date to the
 * to-date of a monthly period generate.
 */
public class ValidateGenerateFy {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody GenerateFyRequest request,
            SettingsStore settings, Out<GenerateFields> fields) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        String raw = request == null || request.year() == null ? "" : request.year().trim();
        if (!raw.matches("\\d{4}")) {
            throw new InvalidSheetRequestException("Enter a fiscal year as yyyy.");
        }
        YearMonth first = YearMonth.of(Integer.parseInt(raw), settings.fiscalStartMonth(sheet));
        LocalDate from = first.atDay(1);
        LocalDate to = first.plusMonths(11).atEndOfMonth();
        fields.set(new GenerateFields(from, to));
    }
}
