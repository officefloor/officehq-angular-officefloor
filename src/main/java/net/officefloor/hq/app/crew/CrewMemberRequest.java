package net.officefloor.hq.app.crew;

import jakarta.validation.constraints.NotBlank;

/** Body of adding a member to a crew: the signed-in user, the crew's name and the person's id. */
public record CrewMemberRequest(@NotBlank String user, String crew, Long personId) {
}
