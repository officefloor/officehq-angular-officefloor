package net.officefloor.hq.app.rate;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.sheet.SheetStore;
import net.officefloor.hq.app.statement.Rollup;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** PUT /api/sheets/{sheetId}/rates: set a grade's rate from a date (or from the start), replacing one with the same grade and from-date, and return it. */
public class SetRate {
    public void set(@PathVariable("sheetId") String sheetId, @RequestBody RateRequest request,
            SheetStore sheets, RateStore store, Audit audit, Rollup rollup, ObjectResponse<Rate> response)
            throws InvalidRateException {
        RateInput in = RateInput.of(request);
        String sheet = sheetId == null ? "" : sheetId.trim();
        if (sheets.today(sheet) == null) throw new InvalidRateException("Load the sheet first.");
        Rollup.Snapshot before = rollup.snapshot(sheet);
        Rate saved = store.set(sheet, in);
        if (saved.from() == null)
            audit.change("RATE_SET", sheet, in.user(), "grade=" + saved.grade(), "rate=" + saved.rate());
        else
            audit.change("RATE_SET", sheet, in.user(), "grade=" + saved.grade(), "rate=" + saved.rate(),
                    "from=" + saved.from());
        rollup.audit(sheet, in.user(), before);
        response.send(saved);
    }
}
