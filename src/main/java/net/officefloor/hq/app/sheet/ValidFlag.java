package net.officefloor.hq.app.sheet;

import java.time.LocalDate;

/** A validated flag: a non-blank reason (trimmed) and the until-date (null for the sheet's today). */
public record ValidFlag(String reason, LocalDate until) {
}
