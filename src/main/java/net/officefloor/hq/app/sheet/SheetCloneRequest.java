package net.officefloor.hq.app.sheet;

import jakarta.validation.constraints.NotBlank;

/** Body of cloning a sheet: the signed-in user and the id of the sheet the clone is made as. */
public record SheetCloneRequest(@NotBlank String user, String toSheet) {
}
