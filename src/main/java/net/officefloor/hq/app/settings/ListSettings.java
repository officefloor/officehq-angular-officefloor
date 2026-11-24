package net.officefloor.hq.app.settings;

import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** GET /api/sheets/{sheetId}/settings: the sheet's clerk limit and roles. */
public class ListSettings {
    public void list(@PathVariable("sheetId") String sheetId,
            @org.springframework.web.bind.annotation.RequestParam(value = "asOf", required = false) String asOf,
            net.officefloor.hq.app.statement.SheetHistory history, SettingsStore store,
            ObjectResponse<Settings> response) {
        String sheet = sheetId == null ? "" : sheetId.trim();
        java.time.LocalDate on = net.officefloor.hq.app.statement.SheetHistory.asOfParam(asOf);
        response.send(on != null ? history.view(sheet, on).settings() : store.get(sheet));
    }
}
