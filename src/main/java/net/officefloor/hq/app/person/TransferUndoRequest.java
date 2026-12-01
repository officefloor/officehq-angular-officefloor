package net.officefloor.hq.app.person;

import jakarta.validation.constraints.NotBlank;

/** Body of undoing the transfer that brought a person to this sheet: the signed-in user. */
public record TransferUndoRequest(@NotBlank String user) {
}
