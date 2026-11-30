package net.officefloor.hq.app.person;

import jakarta.validation.constraints.NotBlank;

/** Body of a hold toggle: the signed-in user. */
public record HoldRequest(@NotBlank String user) {
}
