package net.officefloor.hq.app.rate;

import net.officefloor.plugin.section.clazz.Parameter;
import net.officefloor.web.ObjectResponse;

/** Responds with the rate just set. */
public class RespondWithRate {
    public void respond(@Parameter Rate rate, ObjectResponse<RateResponse> response) {
        response.send(RateResponse.from(rate));
    }
}
