package net.officefloor.hq.app.claim;

import jakarta.validation.constraints.NotBlank;

/** Body of a share: the signed-in user, the person to share the claim with and the share percent. */
public record ClaimShareRequest(@NotBlank String user, Long personId, String share) {
}
