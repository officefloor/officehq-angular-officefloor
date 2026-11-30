package net.officefloor.hq.app.person;

import java.util.List;
import net.officefloor.hq.app.claim.ClaimResponse;
import net.officefloor.hq.app.rate.RateResponse;

/**
 * The people on a sheet, in the order they were added, all their claims, newest first, and the
 * sheet's rate for each grade that has one.
 */
public record PeopleResponse(List<PersonResponse> people, List<ClaimResponse> claims, List<RateResponse> rates) {
}
