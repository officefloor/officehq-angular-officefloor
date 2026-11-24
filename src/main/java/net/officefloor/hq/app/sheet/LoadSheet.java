package net.officefloor.hq.app.sheet;

import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/** PUT /api/sheets/{sheetId}: open the sheet (empty if never loaded before) and return it. */
public class LoadSheet {
    public void load(@PathVariable("sheetId") String sheetId,
            @RequestParam(value = "user", required = false) String user, SheetStore store,
            ObjectResponse<Sheet> response) throws InvalidSheetException {
        String id = sheetId == null ? "" : sheetId.trim();
        String by = user == null ? "" : user.trim();
        if (id.isEmpty() || id.length() > 200) throw new InvalidSheetException("Enter a sheet id.");
        if (by.isEmpty()) throw new InvalidSheetException("Sign in first.");
        response.send(store.open(id, by));
    }
}
