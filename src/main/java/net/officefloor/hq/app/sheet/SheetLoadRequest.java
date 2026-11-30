package net.officefloor.hq.app.sheet;

import jakarta.validation.constraints.NotBlank;

/** Body of a sheet load: the signed-in user's name. */
public record SheetLoadRequest(@NotBlank String user) {
}
