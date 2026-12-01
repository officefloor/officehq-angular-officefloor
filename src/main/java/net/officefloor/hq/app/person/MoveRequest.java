package net.officefloor.hq.app.person;

import jakarta.validation.constraints.NotBlank;

/** Body of moving a person in the list: the signed-in user and the direction, "up" or "down". */
public record MoveRequest(@NotBlank String user, String direction) {
}
