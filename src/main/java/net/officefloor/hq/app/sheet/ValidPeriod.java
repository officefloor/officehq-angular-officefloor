package net.officefloor.hq.app.sheet;

import java.time.LocalDate;

/** A validated period: a trimmed name and from and to dates, inclusive, from not after to. */
public record ValidPeriod(String name, LocalDate from, LocalDate to) {
}
