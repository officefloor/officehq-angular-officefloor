package net.officefloor.hq.app.rate;

import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

/** Responds with the grade's rate as set. */
public class RespondWithRate {
    public void respond(@Val Rate rate, RateRepository repository, ObjectResponse<RateResponse> response) {
        response.send(RateResponse.from(rate, repository.logOf(rate.sheetId(), null)));
    }
}
