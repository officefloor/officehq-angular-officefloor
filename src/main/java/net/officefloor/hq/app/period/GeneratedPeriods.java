package net.officefloor.hq.app.period;

import java.util.List;

/** The result of a generate: how many periods were made, and the periods made. */
public record GeneratedPeriods(int made, List<Period> periods) {
}
