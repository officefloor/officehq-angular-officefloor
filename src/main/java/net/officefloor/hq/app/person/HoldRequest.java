package net.officefloor.hq.app.person;

import jakarta.validation.constraints.NotBlank;

/** Body of a hold: the signed-in user, the from-date (blank for the sheet's today) and an optional to-date. */
public record HoldRequest(@NotBlank String user, String from, String to) {
}
