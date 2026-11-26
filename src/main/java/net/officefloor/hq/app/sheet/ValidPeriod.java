package net.officefloor.hq.app.sheet;

import java.time.LocalDate;

/** A validated period: a trimmed name and from and to dates, inclusive, from not after to;
 *  cap: the most OPEN or PENDING claims a person may have in it (at least 1), or null for none. */
public record ValidPeriod(String name, LocalDate from, LocalDate to, Integer cap) {
}
