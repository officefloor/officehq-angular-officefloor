package net.officefloor.hq.app.person;

import java.time.LocalDate;

/** A validated hold on a person: from a date, to a date (null: no end). */
public record HoldChange(String sheetId, String user, LocalDate from, LocalDate to) {
}
