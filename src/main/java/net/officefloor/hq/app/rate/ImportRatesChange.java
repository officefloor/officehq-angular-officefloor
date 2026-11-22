package net.officefloor.hq.app.rate;

import java.util.List;

/** Checked rate settings from a paste, in the order given. */
public record ImportRatesChange(List<RateChange> rates) {
}
