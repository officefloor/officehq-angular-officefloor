package net.officefloor.hq.app.rate;

import java.util.List;

/** The sheet's own rates in force and the older versions it keeps, as they stand after a change. */
public record RatesResponse(List<RateResponse> rates, List<RateResponse> kept) {
}
