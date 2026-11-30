package net.officefloor.hq.app.claim;

import jakarta.validation.constraints.NotBlank;

/** Body of a claim re-dating: the signed-in user and the claim's new date (yyyy-mm-dd). */
public record ClaimRedateRequest(@NotBlank String user, String date) {
}
