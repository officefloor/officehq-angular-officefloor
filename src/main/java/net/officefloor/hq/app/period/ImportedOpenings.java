package net.officefloor.hq.app.period;

import java.util.List;

/** The result of an opening-balance paste: how many lines went through, and the sheet's periods now. */
public record ImportedOpenings(int count, List<Period> periods) {
}
