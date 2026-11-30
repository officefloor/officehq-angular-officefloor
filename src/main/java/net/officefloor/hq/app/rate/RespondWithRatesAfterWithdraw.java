package net.officefloor.hq.app.rate;

import java.util.List;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

/** Responds with the sheet's rates as they stand after the withdrawal. */
public class RespondWithRatesAfterWithdraw {
    public void respond(@Val ValidRateWithdraw request, RateRepository repository,
            ObjectResponse<List<RateResponse>> response) {
        var log = repository.logOf(request.sheetId(), null);
        response.send(repository.list(request.sheetId()).stream().map(r -> RateResponse.from(r, log)).toList());
    }
}
