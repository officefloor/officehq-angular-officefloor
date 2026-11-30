package net.officefloor.hq.app.settings;

import jakarta.validation.constraints.NotBlank;

/** Body of assigning a role: the signed-in user, the user name given the role, and the role (clerk, steward or viewer). */
public record RoleRequest(@NotBlank String user, String name, String role) {
}
