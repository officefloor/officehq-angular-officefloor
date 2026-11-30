package net.officefloor.hq.app.person;

import jakarta.validation.constraints.NotBlank;

/** Body of transferring a person to another sheet: the signed-in user and the id of the sheet they go to. */
public record TransferRequest(@NotBlank String user, String toSheet) {
}
