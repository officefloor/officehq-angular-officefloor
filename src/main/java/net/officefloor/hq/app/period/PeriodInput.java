package net.officefloor.hq.app.period;

import java.time.LocalDate;

/** A validated period: a non-blank name and a from-date on or before its to-date. */
public record PeriodInput(String name, LocalDate from, LocalDate to, Integer cap) {
}
