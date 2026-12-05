package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.section.clazz.Parameter;
import net.officefloor.web.ObjectResponse;

/** Responds with the clone made: the sheet cloned from and the clone's id. */
public class RespondWithSheetCloned {
    public void respond(@Parameter SheetCloned cloned, ObjectResponse<SheetCloned> response) {
        response.send(cloned);
    }
}
