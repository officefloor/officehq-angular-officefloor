package net.officefloor.hq.app.person;

import java.time.LocalDate;

/** A hold's checked request: its from-date (null: the sheet's today) and to-date (null: open-ended). */
public record HoldInput(LocalDate from, LocalDate to) {
}
