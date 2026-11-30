package net.officefloor.hq.app.person;

import java.util.Map;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

/** Responds with the undone merge: the person restored and the person they had been merged into. */
public class RespondWithMergeUndone {
    public void respond(@Val MergeUndone undone, ObjectResponse<Map<String, String>> response) {
        response.send(Map.of("name", undone.name(), "from", undone.from()));
    }
}
