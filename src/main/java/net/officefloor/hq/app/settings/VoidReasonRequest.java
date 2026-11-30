package net.officefloor.hq.app.settings;

import jakarta.validation.constraints.NotBlank;

/** Body of adding a void reason: the signed-in user and the reason's text. */
public record VoidReasonRequest(@NotBlank String user, String reason) {
}
