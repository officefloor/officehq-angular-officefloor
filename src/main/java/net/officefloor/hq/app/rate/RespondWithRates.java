package net.officefloor.hq.app.rate;

import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

public class RespondWithRates {
    public void respond(@Val RatesResponse rates, ObjectResponse<RatesResponse> response) {
        response.send(rates);
    }
}
