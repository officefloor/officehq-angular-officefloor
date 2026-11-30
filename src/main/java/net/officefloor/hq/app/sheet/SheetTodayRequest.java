package net.officefloor.hq.app.sheet;

import jakarta.validation.constraints.NotBlank;

/** Body of a change to a sheet's today: the signed-in user and the new date (yyyy-mm-dd). */
public record SheetTodayRequest(@NotBlank String user, String today) {
}
