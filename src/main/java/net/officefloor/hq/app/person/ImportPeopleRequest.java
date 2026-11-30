package net.officefloor.hq.app.person;

import jakarta.validation.constraints.NotBlank;

/** Body of an import of people: the signed-in user and the pasted text, one name,grade,terms,contact per line. */
public record ImportPeopleRequest(@NotBlank String user, String text) {
}
