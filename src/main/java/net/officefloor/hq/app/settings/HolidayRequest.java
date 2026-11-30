package net.officefloor.hq.app.settings;

import jakarta.validation.constraints.NotBlank;

/** Body of adding a holiday: the signed-in user and the date (yyyy-mm-dd; blank: the sheet's today). */
public record HolidayRequest(@NotBlank String user, String date) {
}
