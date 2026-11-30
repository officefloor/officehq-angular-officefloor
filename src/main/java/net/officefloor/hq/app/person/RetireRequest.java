package net.officefloor.hq.app.person;

import jakarta.validation.constraints.NotBlank;

/** Body of a retirement: the signed-in user and the date (yyyy-mm-dd) retired from; blank for the sheet's today. */
public record RetireRequest(@NotBlank String user, String date) {
}
