package net.officefloor.hq.app.period;

import java.util.List;

/** How many periods a generate made, and the periods it made. */
public record GeneratedPeriodsResponse(int made, List<PeriodResponse> periods) {
}
