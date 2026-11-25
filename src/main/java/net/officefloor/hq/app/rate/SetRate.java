package net.officefloor.hq.app.rate;

import net.officefloor.hq.app.settings.Role;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.sheet.SheetStore;
import net.officefloor.hq.app.statement.Rollup;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** PUT /api/sheets/{sheetId}/rates: set a grade's rate from a date (or from the start), replacing one with the same grade and from-date, and return it. */
public class SetRate {
    public void set(@PathVariable("sheetId") String sheetId, @RequestBody RateRequest request,
            SheetStore sheets, net.officefloor.hq.app.settings.GradeStore grades, RateStore store, Audit audit, Rollup rollup, SettingsStore roles, ObjectResponse<Rate> response)
            throws InvalidRateException {
        RateInput in = RateInput.of(request);
        String sheet = sheetId == null ? "" : sheetId.trim();
        if (sheets.today(sheet) == null) throw new InvalidRateException("Load the sheet first.");
        if (roles.viewer(sheet, in.user())) throw new InvalidRateException(Role.VIEWER_REFUSED);
        if (roles.archived(sheet)) throw new InvalidRateException(Role.ARCHIVED_REFUSED);
        if (!grades.exists(sheet, in.grade())) throw new InvalidRateException("Choose one of the sheet's grades.");
        Rollup.Snapshot before = rollup.snapshot(sheet);
        Rate saved = store.set(sheet, in);
        java.util.List<String> fields = new java.util.ArrayList<>();
        fields.add("grade=" + saved.grade());
        fields.add("rate=" + saved.rate());
        if (saved.from() != null) fields.add("from=" + saved.from());
        if (saved.to() != null) fields.add("to=" + saved.to());
        audit.change("RATE_SET", sheet, in.user(), fields.toArray(new String[0]));
        rollup.audit(sheet, in.user(), before);
        response.send(saved);
    }
}
