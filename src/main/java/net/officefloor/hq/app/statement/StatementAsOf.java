package net.officefloor.hq.app.statement;

import java.time.LocalDate;

/** The date a statement is taken as of; {@code date} is null for a statement taken now. */
public record StatementAsOf(LocalDate date) {
}
