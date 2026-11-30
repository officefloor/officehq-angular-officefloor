package net.officefloor.hq.app.claim;

import jakarta.validation.constraints.NotBlank;

/** Body of adding a proof to a claim: the signed-in user. */
public record ClaimProofRequest(@NotBlank String user) {
}
