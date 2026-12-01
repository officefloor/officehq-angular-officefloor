package net.officefloor.hq.app.rate;

import java.util.List;

/** A rate import whose every line passed the rate form's rules: who, and the rates in pasted order. */
public record ValidRateImport(String user, List<ValidRate> rates) {
}
