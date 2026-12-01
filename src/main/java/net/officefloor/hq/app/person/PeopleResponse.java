package net.officefloor.hq.app.person;

import java.util.List;
import net.officefloor.hq.app.claim.ClaimResponse;
import net.officefloor.hq.app.period.PeriodResponse;
import net.officefloor.hq.app.rate.RateResponse;

/**
 * The people on a sheet, in the order they were added, all their claims, newest first, and the
 * sheet's rate for each grade that has one, its periods by from-date, and
 * every patron each person has named, and every watch on a person, in the order it was started, and every tag ever used on a claim of the sheet, sorted; and the rates of the sheet's parents up to three levels up, each marked with its level, which a grade with no rate in force on a date falls back to (with the older versions each keeps); and the sheet's older rate versions kept for the claims added before a forward-only rate replaced them.
 */
public record PeopleResponse(List<PersonResponse> people, List<ClaimResponse> claims, List<RateResponse> rates,
        List<PeriodResponse> periods, List<PatronResponse> patrons, List<WatchResponse> watches, List<String> tags,
        List<RateResponse> inheritedRates, List<RateResponse> keptRates) {
}
