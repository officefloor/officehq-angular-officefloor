package net.officefloor.hq.app.period;

import java.util.List;
import net.officefloor.plugin.section.clazz.Parameter;
import net.officefloor.web.ObjectResponse;

/** Responds with how many periods a generate made, and those periods. */
public class RespondWithGeneratedPeriods {
    public void respond(@Parameter List<Period> made, ObjectResponse<GeneratedPeriodsResponse> response) {
        response.send(new GeneratedPeriodsResponse(made.size(), made.stream().map(PeriodResponse::from).toList()));
    }
}
