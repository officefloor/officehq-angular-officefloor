package net.officefloor.hq.app.sheet;

import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** Responds whether a sheet with this id exists (has been loaded); never creates it. */
public class RespondWithSheetExists {
    public void respond(@PathVariable("sheetId") String sheetId, SheetRepository sheets,
            ObjectResponse<Boolean> response) {
        response.send(sheets.exists(sheetId.trim()));
    }
}
