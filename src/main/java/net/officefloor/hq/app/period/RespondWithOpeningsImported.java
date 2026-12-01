package net.officefloor.hq.app.period;

import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

public class RespondWithOpeningsImported {
    public void respond(@Val OpeningsImported imported, ObjectResponse<OpeningsImported> response) {
        response.send(imported);
    }
}
