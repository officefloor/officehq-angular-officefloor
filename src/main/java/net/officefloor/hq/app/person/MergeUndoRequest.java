package net.officefloor.hq.app.person;

import jakarta.validation.constraints.NotBlank;

/** Body of undoing the last merge into a person: the signed-in user. */
public record MergeUndoRequest(@NotBlank String user) {
}
