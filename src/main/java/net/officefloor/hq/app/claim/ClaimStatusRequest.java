package net.officefloor.hq.app.claim;

import jakarta.validation.constraints.NotBlank;

/**
 * Body of a claim status change: the signed-in user, the action (open, settle, void, approve or reject)
 * and, for a settle in a bulk settle, the key of that bulk settle (null: settled one at a time),
 * and, for a settle, the date to settle it as of (yyyy-mm-dd; null or blank: as it stands now),
 * and, for a reject, its reason (typed) or, for a void, its reason (chosen from the sheet's void reasons).
 */
public record ClaimStatusRequest(@NotBlank String user, String action, String reason, String batch, String on) {
}
