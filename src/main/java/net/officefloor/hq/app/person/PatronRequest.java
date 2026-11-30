package net.officefloor.hq.app.person;

import jakarta.validation.constraints.NotBlank;

/** Body of naming a patron: the signed-in user and the id of the person to name. */
public record PatronRequest(@NotBlank String user, Long patronId) {
}
