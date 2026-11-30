package net.officefloor.hq.app.period;

import java.util.List;

/** The result of generating monthly periods: how many were made, and the sheet's periods now. */
public record PeriodsGenerated(int made, List<PeriodResponse> periods) {
}
