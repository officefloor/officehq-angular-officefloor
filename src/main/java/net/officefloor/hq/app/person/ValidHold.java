package net.officefloor.hq.app.person;

import java.time.LocalDate;

/** A checked hold of a person: the sheet, the signed-in user, its from-date and its to-date (null for none). */
public record ValidHold(String sheetId, String user, LocalDate from, LocalDate to) {
}
