package net.officefloor.hq.app.rate;

import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * POST /api/sheets/{sheetId}/rates/preview: how many OPEN and PENDING claims of the grade would show a
 * different due were the candidate rate to apply to the grade on every date, and the sum of the
 * differences. Nothing is saved or audited.
 */
public class PreviewRate {
    public void preview(@PathVariable("sheetId") String sheetId, @Val RateFields fields, Rollup rollup,
            ObjectResponse<Rollup.Preview> response) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        response.send(rollup.preview(sheet, fields.grade(), fields.rate()));
    }
}
