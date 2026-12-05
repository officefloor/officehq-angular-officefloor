package net.officefloor.hq.app.period;

import java.time.LocalDate;

/** A period once read and checked on its own: a trimmed name and from-date on or before its to-date. */
public record ValidPeriod(String name, LocalDate from, LocalDate to, Integer cap) {
}
