package net.officefloor.hq.app.statement;

import java.util.List;
import net.officefloor.hq.app.claim.ClaimResponse;
import net.officefloor.hq.app.person.PersonResponse;

/** A person after a statement, and their claims, newest first. */
public record StatementResponse(PersonResponse person, List<ClaimResponse> claims) {
}
