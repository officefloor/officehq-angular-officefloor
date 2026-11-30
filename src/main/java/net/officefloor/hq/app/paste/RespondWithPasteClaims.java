package net.officefloor.hq.app.paste;

import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

public class RespondWithPasteClaims {
    public void respond(@Val PastedClaims pasted, ObjectResponse<PastedClaims> response) {
        response.send(pasted);
    }
}
