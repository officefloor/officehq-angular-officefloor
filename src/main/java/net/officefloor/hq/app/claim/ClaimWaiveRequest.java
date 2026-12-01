package net.officefloor.hq.app.claim;

import jakarta.validation.constraints.NotBlank;

/** Body of a waive: the signed-in user. */
public record ClaimWaiveRequest(@NotBlank String user) {
}
