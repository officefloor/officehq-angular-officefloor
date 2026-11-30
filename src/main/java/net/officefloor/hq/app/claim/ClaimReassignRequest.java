package net.officefloor.hq.app.claim;

import jakarta.validation.constraints.NotBlank;

/** Body of a claim reassignment: the signed-in user and the id of the person the claim moves to. */
public record ClaimReassignRequest(@NotBlank String user, Long personId) {
}
