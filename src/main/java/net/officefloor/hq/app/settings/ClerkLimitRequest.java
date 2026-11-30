package net.officefloor.hq.app.settings;

import jakarta.validation.constraints.NotBlank;

/** Body of saving the settings: the signed-in user and the clerk limit (two decimals; blank: no limit). */
public record ClerkLimitRequest(@NotBlank String user, String clerkLimit) {
}
