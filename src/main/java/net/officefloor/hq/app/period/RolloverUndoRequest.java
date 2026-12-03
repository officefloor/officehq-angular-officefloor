package net.officefloor.hq.app.period;

import jakarta.validation.constraints.NotBlank;

/** Body of undoing the last rollover: the signed-in user. */
public record RolloverUndoRequest(@NotBlank String user) {
}
