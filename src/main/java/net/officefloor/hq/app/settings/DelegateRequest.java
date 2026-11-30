package net.officefloor.hq.app.settings;

import jakarta.validation.constraints.NotBlank;

/** Body of delegating the steward role: the signed-in user, the user given it, and the from- and to-date (yyyy-mm-dd; blank from: the sheet's today, blank to: the from-date). */
public record DelegateRequest(@NotBlank String user, String name, String from, String to) {
}
