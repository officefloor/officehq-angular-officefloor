package net.officefloor.hq.app.claim;

import jakarta.validation.constraints.NotBlank;

/** Body of a comment: the signed-in user and the comment's text. */
public record ClaimCommentRequest(@NotBlank String user, String text) {
}
