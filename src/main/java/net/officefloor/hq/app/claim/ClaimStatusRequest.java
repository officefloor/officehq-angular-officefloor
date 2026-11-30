package net.officefloor.hq.app.claim;

import jakarta.validation.constraints.NotBlank;

/** Body of a claim status change: the signed-in user and the action (open, settle or void). */
public record ClaimStatusRequest(@NotBlank String user, String action) {
}
