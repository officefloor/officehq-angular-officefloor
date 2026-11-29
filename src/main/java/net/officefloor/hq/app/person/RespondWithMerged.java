package net.officefloor.hq.app.person;

import java.util.Map;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

/** Responds with the merge that went through: the names merged. */
public class RespondWithMerged {
    public void respond(@Val Merged merged, ObjectResponse<Map<String, String>> response) {
        response.send(Map.of("from", merged.from(), "into", merged.into()));
    }
}
