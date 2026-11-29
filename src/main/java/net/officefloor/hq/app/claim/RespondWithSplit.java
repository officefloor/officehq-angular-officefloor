package net.officefloor.hq.app.claim;

import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

/** Responds with the claim split and the new claim split off it. */
public class RespondWithSplit {
    public void respond(@Val SplitResponse split, ObjectResponse<SplitResponse> response) {
        response.send(split);
    }
}
