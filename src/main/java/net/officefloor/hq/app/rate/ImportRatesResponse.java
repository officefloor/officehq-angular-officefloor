package net.officefloor.hq.app.rate;

import java.util.List;

/** How many rates the import set, and each rate as set, in order. */
public record ImportRatesResponse(int set, List<RateResponse> rates) {
}
