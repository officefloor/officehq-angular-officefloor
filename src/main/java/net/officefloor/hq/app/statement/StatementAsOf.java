package net.officefloor.hq.app.statement;

import java.time.LocalDate;

/** The date a statement is taken as of, on or before the sheet's today; null: now, on the sheet's today. */
public record StatementAsOf(LocalDate date) {
}
