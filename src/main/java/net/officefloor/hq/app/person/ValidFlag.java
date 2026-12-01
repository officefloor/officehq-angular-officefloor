package net.officefloor.hq.app.person;

import java.time.LocalDate;

/** A validated flag: its until-date is null when the sheet's today is to be taken. */
public record ValidFlag(String user, String reason, LocalDate until) {
}
