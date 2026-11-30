package net.officefloor.hq.app.claim;

import jakarta.validation.constraints.NotBlank;

/** Body of a defer: the signed-in user and the date (yyyy-mm-dd) the claim is deferred until. */
public record ClaimDeferRequest(@NotBlank String user, String until) {
}
