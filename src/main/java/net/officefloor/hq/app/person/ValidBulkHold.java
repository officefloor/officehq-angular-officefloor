package net.officefloor.hq.app.person;

import java.time.LocalDate;
import java.util.List;

/** A validated bulk hold: dates null when not given; no ids when nothing may be held (a viewer). */
public record ValidBulkHold(String user, LocalDate from, LocalDate to, List<Long> personIds) {
}
