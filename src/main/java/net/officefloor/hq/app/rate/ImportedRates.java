package net.officefloor.hq.app.rate;

import java.util.List;

/** The checked lines of a rate import, in the order given. */
public record ImportedRates(List<RateInput> lines) {
}
