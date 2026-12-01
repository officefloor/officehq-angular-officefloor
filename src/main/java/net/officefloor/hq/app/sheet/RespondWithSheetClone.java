package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

public class RespondWithSheetClone {
    public void respond(@Val SheetCloneResponse clone, ObjectResponse<SheetCloneResponse> response) {
        response.send(clone);
    }
}
