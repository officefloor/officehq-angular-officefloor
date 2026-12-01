package net.officefloor.hq.app.rate;

import java.util.List;

/** What a rate import set: how many, and each rate as set, in pasted order. */
public record RateImportResponse(int set, List<RateResponse> rates) {
}
