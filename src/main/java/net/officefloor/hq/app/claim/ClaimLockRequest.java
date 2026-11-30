package net.officefloor.hq.app.claim;

import jakarta.validation.constraints.NotBlank;

/** Body of opening or cancelling a claim's editor: the signed-in user. */
public record ClaimLockRequest(@NotBlank String user) {
}
