package net.officefloor.hq.app.claim;

import jakarta.validation.constraints.NotBlank;

/** Body of setting a claim's due-by: the signed-in user and the new due-by (yyyy-mm-dd). */
public record ClaimDueByRequest(@NotBlank String user, String dueBy) {
}
