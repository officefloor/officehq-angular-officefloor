package net.officefloor.hq.app.person;

import jakarta.validation.constraints.NotBlank;

/** Body of adding an alias: the signed-in user and the alias. */
public record AliasRequest(@NotBlank String user, String alias) {
}
