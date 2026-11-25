package net.officefloor.hq.app.period;

import net.officefloor.hq.app.settings.Role;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.sheet.SheetStore;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** POST /api/sheets/{sheetId}/periods: add a period (unique name, no overlap) and return it. */
public class AddPeriod {
    public void add(@PathVariable("sheetId") String sheetId, @RequestBody PeriodRequest request,
            SheetStore sheets, PeriodStore store, Audit audit, SettingsStore roles, ObjectResponse<Period> response)
            throws InvalidPeriodException {
        PeriodInput in = PeriodInput.of(request);
        String sheet = sheetId == null ? "" : sheetId.trim();
        if (sheets.today(sheet) == null) throw new InvalidPeriodException("Load the sheet first.");
        if (roles.viewer(sheet, in.user())) throw new InvalidPeriodException(Role.VIEWER_REFUSED);
        if (roles.archived(sheet)) throw new InvalidPeriodException(Role.ARCHIVED_REFUSED);
        Period saved = store.add(sheet, in);
        if (saved.cap() == null)
            audit.change("PERIOD_ADDED", sheet, in.user(), "period=" + saved.name(), "from=" + saved.from(),
                    "to=" + saved.to());
        else
            audit.change("PERIOD_ADDED", sheet, in.user(), "period=" + saved.name(), "from=" + saved.from(),
                    "to=" + saved.to(), "cap=" + saved.cap());
        response.send(saved);
    }
}
