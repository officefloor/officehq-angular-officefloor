package net.officefloor.hq.app.period;

import java.util.List;

/** The response to a generate: how many periods were made, and the periods made. */
public record PeriodGenerated(int made, List<PeriodResponse> periods) {
}
