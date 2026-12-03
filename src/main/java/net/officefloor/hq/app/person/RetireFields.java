package net.officefloor.hq.app.person;

import java.time.LocalDate;

/** A retirement once validated: the date retired from, null when left blank (the sheet's today). */
public record RetireFields(LocalDate from) {
}
