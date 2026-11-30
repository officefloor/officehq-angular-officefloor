package net.officefloor.hq.app.period;

import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

/** Responds with how many periods were made and the periods themselves. */
public class RespondWithGenerated {
    public void respond(@Val GeneratedPeriods made, PeriodRepository repository, ObjectResponse<GenerateResponse> response) {
        response.send(new GenerateResponse(made.periods().size(),
                made.periods().stream().map(p -> PeriodResponse.from(p, false, repository.claimsCount(p))).toList()));
    }
}
