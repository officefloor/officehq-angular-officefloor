package net.officefloor.hq.app.claim;

import jakarta.validation.constraints.NotBlank;

/** Body of a split: the signed-in user and the amount split off the claim. */
public record ClaimSplitRequest(@NotBlank String user, String amount) {
}
