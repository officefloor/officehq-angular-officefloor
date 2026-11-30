package net.officefloor.hq.app.claim;

import jakarta.validation.constraints.NotBlank;

/** Body of a re-settle: the signed-in user. */
public record ClaimResettleRequest(@NotBlank String user) {
}
