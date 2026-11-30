package net.officefloor.hq.app.quickadd;

import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

public class RespondWithQuickAdd {
    public void respond(@Val QuickAddResponse added, ObjectResponse<QuickAddResponse> response) {
        response.send(added);
    }
}
