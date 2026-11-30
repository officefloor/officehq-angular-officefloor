package net.officefloor.hq.app.claim;

import jakarta.validation.constraints.NotBlank;

/** Body of a remind: the signed-in user. */
public record ClaimRemindRequest(@NotBlank String user) {
}
