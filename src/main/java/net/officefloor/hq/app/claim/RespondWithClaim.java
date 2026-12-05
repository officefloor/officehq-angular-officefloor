package net.officefloor.hq.app.claim;

import net.officefloor.plugin.section.clazz.Parameter;
import net.officefloor.web.ObjectResponse;

/** Responds with the claim as it is after a change. */
public class RespondWithClaim {
    public void respond(@Parameter Claim claim, ClaimLog log, ObjectResponse<ClaimResponse> response) {
        response.send(ClaimResponse.from(claim, log.lines(claim.sheetId(), claim.id())));
    }
}
