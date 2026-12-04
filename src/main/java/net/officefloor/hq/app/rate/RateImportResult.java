package net.officefloor.hq.app.rate;

import java.util.List;

/** What a rate import set: how many, and each rate as set, in order. */
public record RateImportResult(int set, List<Rate> rates) {
}
