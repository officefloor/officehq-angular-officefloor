package net.officefloor.hq.app.period;

import java.util.List;

/** The result of a rollover: how many periods of the new fiscal year were made, and the sheet's periods now. */
public record RolledOver(int made, List<Period> periods) {
}
