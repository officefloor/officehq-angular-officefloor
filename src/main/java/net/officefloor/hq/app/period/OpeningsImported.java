package net.officefloor.hq.app.period;

import java.util.List;

/** How many opening balance lines went through, and the sheet's periods after them. */
public record OpeningsImported(int imported, List<PeriodResponse> periods) {
}
