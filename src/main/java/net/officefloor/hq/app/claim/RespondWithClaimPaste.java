package net.officefloor.hq.app.claim;

import net.officefloor.plugin.section.clazz.Parameter;
import net.officefloor.web.ObjectResponse;

/** Responds with how many claims the paste added. */
public class RespondWithClaimPaste {
    public void respond(@Parameter ClaimPasteResponse result, ObjectResponse<ClaimPasteResponse> response) {
        response.send(result);
    }
}
