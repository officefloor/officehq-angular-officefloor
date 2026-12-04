package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

/** Responds with the loaded sheet. */
public class RespondWithSheet {
    public void respond(@Val Sheet sheet, ObjectResponse<Sheet> response) {
        response.send(sheet);
    }
}
