package net.officefloor.hq.app.person;

import jakarta.validation.constraints.NotBlank;

/** Body of watching a person: the signed-in user and whether they are to watch (true) or stop (false). */
public record WatchRequest(@NotBlank String user, Boolean watch) {
}
