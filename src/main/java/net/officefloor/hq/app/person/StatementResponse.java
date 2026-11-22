package net.officefloor.hq.app.person;

import java.util.List;
import net.officefloor.hq.app.claim.ClaimResponse;

/** After a statement: the person, and their claims (newest first) as they now stand. */
public record StatementResponse(PersonResponse person, List<ClaimResponse> claims) {
}
