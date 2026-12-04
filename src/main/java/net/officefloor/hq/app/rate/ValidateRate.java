package net.officefloor.hq.app.rate;

import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.plugin.variable.Out;
import net.officefloor.hq.app.sheet.SheetIds;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Validate a rate before anything is written. */
public class ValidateRate {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody RateRequest request,
            net.officefloor.hq.app.grade.GradeStore grades, Out<RateFields> fields)
            throws InvalidSheetRequestException {
        RateFields checked = RateRules.check(request);
        grades.refuseUnknown(SheetIds.check(sheetId), checked.grade());
        fields.set(checked);
    }
}
