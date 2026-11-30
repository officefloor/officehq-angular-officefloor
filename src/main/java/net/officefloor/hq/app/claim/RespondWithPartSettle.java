package net.officefloor.hq.app.claim;

import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

/** Responds with the claim part-settled and the new claim split off and settled (or pending). */
public class RespondWithPartSettle {
    public void respond(@Val PartSettled result, ObjectResponse<SplitResponse> response) {
        response.send(new SplitResponse(result.split().original(), result.settled()));
    }
}
