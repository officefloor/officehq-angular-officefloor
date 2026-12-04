package net.officefloor.hq.app.rate;

import java.util.List;

/** The imported rates, in the order of their lines, each checked by the rate form's rules. */
public record RateImportLines(List<RateFields> rates) {
}
