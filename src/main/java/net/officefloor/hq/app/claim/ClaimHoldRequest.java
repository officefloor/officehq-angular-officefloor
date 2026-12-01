package net.officefloor.hq.app.claim;

import jakarta.validation.constraints.NotBlank;

/** Body of a hold toggle: the signed-in user. */
public record ClaimHoldRequest(@NotBlank String user) {
}
