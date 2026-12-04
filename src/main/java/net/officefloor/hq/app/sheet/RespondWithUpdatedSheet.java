package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.section.clazz.Parameter;
import net.officefloor.web.ObjectResponse;

/** Responds with the sheet as it is after a change. */
public class RespondWithUpdatedSheet {
    public void respond(@Parameter Sheet sheet, ObjectResponse<Sheet> response) {
        response.send(sheet);
    }
}
