package net.officefloor.hq.app.period;

import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Validate a generate of a calendar year's quarters: the year must be yyyy. */
public class ValidateGenerateQuarters {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody GenerateFyRequest request,
            Out<QuarterYear> year) throws InvalidSheetRequestException {
        SheetIds.check(sheetId);
        String raw = request == null || request.year() == null ? "" : request.year().trim();
        if (!raw.matches("\\d{4}")) {
            throw new InvalidSheetRequestException("Enter a year as yyyy.");
        }
        year.set(new QuarterYear(Integer.parseInt(raw)));
    }
}
