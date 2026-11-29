package net.officefloor.hq.app.person;

import java.util.Map;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

/** Responds with the transfer that went through: the name transferred and the sheet it went to. */
public class RespondWithTransferred {
    public void respond(@Val ValidTransfer request, @Val Transferred transferred, ObjectResponse<Map<String, String>> response) {
        response.send(Map.of("name", transferred.name(), "to", request.toSheetId()));
    }
}
