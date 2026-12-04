package net.officefloor.hq.app.period;

import java.util.List;

/** A rollover done: how many of the next fiscal year's periods were made, and those periods. */
public record RolloverResult(int made, List<Period> periods) {
}
