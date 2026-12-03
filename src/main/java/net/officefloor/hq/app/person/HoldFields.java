package net.officefloor.hq.app.person;

import java.time.LocalDate;

/** A hold once validated: from-date (null when blank: the sheet's today) and to-date (null: open-ended). */
public record HoldFields(LocalDate from, LocalDate to) {
}
