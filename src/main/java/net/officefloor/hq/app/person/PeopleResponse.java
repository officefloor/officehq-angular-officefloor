package net.officefloor.hq.app.person;

import java.util.List;
import net.officefloor.hq.app.claim.ClaimResponse;

/** The people on a sheet, in the order they were added, and all their claims, newest first. */
public record PeopleResponse(List<PersonResponse> people, List<ClaimResponse> claims) {
}
