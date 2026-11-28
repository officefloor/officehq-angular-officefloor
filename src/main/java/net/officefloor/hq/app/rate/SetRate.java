package net.officefloor.hq.app.rate;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.Rollup;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Set a grade's rate (from a date, or from the beginning of time) on the sheet. A refused set writes nothing. */
public class SetRate {
    public void set(@PathVariable("sheetId") String sheetId, @RequestBody RateRequest request,
            SheetRepository sheets, net.officefloor.hq.app.grade.GradeRepository grades, RateRepository rates, Audit audit, Rollup rollup,
            net.officefloor.hq.app.setting.SettingRepository settings, ObjectResponse<RateResponse> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        String by = SheetIds.user(request == null ? null : request.by());
        settings.refuseViewer(id, by);
        if (request == null) throw new InvalidSheetException("Choose a grade.");
        RateFields.Parsed parsed = RateFields.parse(grades.all(id), request.grade(), request.pct(), request.from(), request.to());
        if (sheets.today(id) == null) throw new InvalidSheetException("Load the sheet first.");
        response.send(RateSetter.apply(id, by, parsed, sheets.today(id), rates, audit, rollup));
    }
}
