package net.officefloor.hq.app.rate;

import java.util.List;

/** The checked lines of a rate import, in order. */
public record ImportedRates(List<ValidRate> rates) {
}
