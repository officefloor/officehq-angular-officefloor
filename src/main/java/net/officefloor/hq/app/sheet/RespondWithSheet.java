package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

/** Responds with the opened sheet. */
public class RespondWithSheet {
    public void respond(@Val SheetResponse sheet, ObjectResponse<SheetResponse> response) {
        response.send(sheet);
    }
}
