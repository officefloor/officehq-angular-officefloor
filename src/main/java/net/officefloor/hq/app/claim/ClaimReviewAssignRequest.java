package net.officefloor.hq.app.claim;

import jakarta.validation.constraints.NotBlank;

/** Body of a review assignment: the signed-in user, and the user the REVIEW claim is assigned to. */
public record ClaimReviewAssignRequest(@NotBlank String user, String assignee) {
}
