package net.officefloor.hq.app.claim;

import jakarta.validation.constraints.NotBlank;

/** Body of a claim reassignment: the signed-in user and the id of the person the claim moves to. */
/* bulk: a move of selected claims together, where a claim already the person's is moved (relisted) too. */
public record ClaimReassignRequest(@NotBlank String user, Long personId, Boolean bulk) {
}
