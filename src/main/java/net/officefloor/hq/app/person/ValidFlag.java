package net.officefloor.hq.app.person;

import java.time.LocalDate;

/** A checked flag of a person by a steward: the reason and the inclusive until-date. */
public record ValidFlag(String sheetId, String user, String reason, LocalDate until) {
}
