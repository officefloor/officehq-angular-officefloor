package net.officefloor.hq.app.person;

import java.util.List;
import net.officefloor.hq.app.claim.ClaimResponse;
import net.officefloor.hq.app.period.PeriodResponse;
import net.officefloor.hq.app.rate.RateResponse;

/**
 * The people on a sheet, in the order they were added, all their claims, newest first, and the
 * sheet's rate for each grade that has one, and its periods by from-date.
 */
public record PeopleResponse(List<PersonResponse> people, List<ClaimResponse> claims, List<RateResponse> rates,
        List<PeriodResponse> periods) {
}
