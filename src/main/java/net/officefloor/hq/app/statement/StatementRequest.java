package net.officefloor.hq.app.statement;

import jakarta.validation.constraints.NotBlank;

/** Body of a statement: the signed-in user taking it. */
public record StatementRequest(@NotBlank String user) {
}
