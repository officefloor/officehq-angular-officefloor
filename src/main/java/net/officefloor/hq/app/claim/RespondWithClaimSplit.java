package net.officefloor.hq.app.claim;

import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

/** Responds with the claims of a split: the original as it now stands, and the new claim. */
public class RespondWithClaimSplit {
    public void respond(@Val ClaimSplitResponse split, ObjectResponse<ClaimSplitResponse> response) {
        response.send(split);
    }
}
