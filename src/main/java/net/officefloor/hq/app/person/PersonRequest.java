package net.officefloor.hq.app.person;

import jakarta.validation.constraints.NotBlank;

/**
 * Body of an add or edit of a person: the signed-in user, the name and the grade (A, B or C). An
 * edit also gives the version of the person its editor loaded; the save is refused when the
 * stored person has moved on since.
 */
public record PersonRequest(@NotBlank String user, String name, String grade, Long version) {
}
