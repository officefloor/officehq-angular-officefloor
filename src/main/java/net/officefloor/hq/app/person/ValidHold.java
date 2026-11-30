package net.officefloor.hq.app.person;

import java.time.LocalDate;

/** A validated hold: its from-date is null when the sheet's today is to be taken; its to-date null when open-ended. */
public record ValidHold(String user, LocalDate from, LocalDate to) {
}
