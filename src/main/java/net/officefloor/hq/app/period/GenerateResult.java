package net.officefloor.hq.app.period;

import java.util.List;

/** A generate done: how many periods were made, and those periods, by month. */
public record GenerateResult(int made, List<Period> periods) {
}
