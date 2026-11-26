package net.officefloor.hq.app.sheet;

import java.util.List;

/** A validated import of rates, in the order of its lines, each as the rate form would have it. */
public record ValidRates(List<ValidRate> rates) {
}
