package net.officefloor.hq.app.claim;

import jakarta.validation.constraints.NotBlank;

/**
 * Body of a claim status change: the signed-in user, the action (open, settle, void, approve or reject)
 * and, for a reject, its reason.
 */
public record ClaimStatusRequest(@NotBlank String user, String action, String reason) {
}
