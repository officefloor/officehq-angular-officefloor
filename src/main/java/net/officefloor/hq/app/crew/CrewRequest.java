package net.officefloor.hq.app.crew;

import jakarta.validation.constraints.NotBlank;

/** Body of adding a crew: the signed-in user, the crew's name and its lead (a person's id). */
public record CrewRequest(@NotBlank String user, String name, Long leadId) {
}
