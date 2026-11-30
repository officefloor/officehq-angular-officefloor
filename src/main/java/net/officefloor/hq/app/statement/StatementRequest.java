package net.officefloor.hq.app.statement;

import jakarta.validation.constraints.NotBlank;

/**
 * Body of a statement: the signed-in user taking it, and the date (yyyy-mm-dd) it is taken as of; null or
 * blank takes it now.
 */
public record StatementRequest(@NotBlank String user, String asOf) {
}
