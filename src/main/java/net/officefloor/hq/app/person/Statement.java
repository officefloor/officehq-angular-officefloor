package net.officefloor.hq.app.person;

import java.util.List;
import net.officefloor.hq.app.claim.ClaimResponse;

/** A statement taken: the person as they are after it, their claims (newest first) and how many it bound. */
public record Statement(PersonResponse person, List<ClaimResponse> claims, int bound) {
}
