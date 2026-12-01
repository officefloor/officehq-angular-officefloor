package net.officefloor.hq.app.claim;

import jakarta.validation.constraints.NotBlank;

/** Body of adding a proof to a claim: the signed-in user, and the proof's kind (receipt or photo; blank or left out: receipt, none chosen). */
public record ClaimProofRequest(@NotBlank String user, String kind) {
}
