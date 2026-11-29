package net.officefloor.hq.app.period;

import java.util.List;

/** The result of a generate as the screen sees it: how many periods were made, and those periods. */
public record GenerateResponse(int made, List<PeriodResponse> periods) {
}
