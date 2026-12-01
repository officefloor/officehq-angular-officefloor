package net.officefloor.hq.app.claim;

import jakarta.validation.constraints.NotBlank;

/** Body of a claim line: the signed-in user, the line's label, its quantity and its unit amount as typed. */
public record ClaimLineRequest(@NotBlank String user, String label, String qty, String unit) {
}
