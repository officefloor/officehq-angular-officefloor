package net.officefloor.hq.app.sheet;

import jakarta.validation.constraints.NotBlank;

/** Body of a sheet archive: the signed-in user's name. */
public record SheetArchiveRequest(@NotBlank String user) {
}
