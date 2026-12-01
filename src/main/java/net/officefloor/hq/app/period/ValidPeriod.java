package net.officefloor.hq.app.period;

import java.time.LocalDate;

/** A period that passed validation of its own fields: who adds it, its trimmed name and its dates. */
public record ValidPeriod(String user, String name, LocalDate from, LocalDate to, Integer cap) {
}
