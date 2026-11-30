package net.officefloor.hq.app.person;

import java.time.LocalDate;

/** A validated retirement: its date is null when the sheet's today is to be taken. */
public record ValidRetire(String user, LocalDate date) {
}
