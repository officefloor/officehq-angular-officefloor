package net.officefloor.hq.app.period;

import java.util.List;

/** How many monthly periods were made, and those periods, earliest first. */
public record GeneratePeriodsResponse(int made, List<PeriodResponse> periods) {
}
