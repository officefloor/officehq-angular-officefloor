package net.officefloor.hq.app.period;

import java.time.YearMonth;
import net.officefloor.hq.app.SignedInUser;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * Validate a year end rollover: stewards only, and the fiscal year as yyyy. The old fiscal year and the
 * next one are worked out as the fiscal year generator does (twelve months from the sheet's fiscal start month).
 */
public class ValidateRollover {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody RolloverRequest request,
            @RequestHeader(name = SignedInUser.HEADER, required = false) String user, SettingsStore settings,
            Out<RolloverFields> fields) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        String by = SignedInUser.name(user);
        if (!SettingsStore.STEWARD.equals(settings.role(sheet, by))) {
            throw new InvalidSheetRequestException("Only a steward may roll the year over.");
        }
        String raw = request == null || request.year() == null ? "" : request.year().trim();
        if (!raw.matches("\\d{4}")) {
            throw new InvalidSheetRequestException("Enter a fiscal year as yyyy.");
        }
        int year = Integer.parseInt(raw);
        int startMonth = settings.fiscalStartMonth(sheet);
        fields.set(new RolloverFields(year, fy(year, startMonth), fy(year + 1, startMonth)));
    }

    private static GenerateFields fy(int year, int startMonth) {
        YearMonth first = YearMonth.of(year, startMonth);
        return new GenerateFields(first.atDay(1), first.plusMonths(11).atEndOfMonth());
    }
}
