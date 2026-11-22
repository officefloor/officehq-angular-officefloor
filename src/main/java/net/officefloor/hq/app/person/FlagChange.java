package net.officefloor.hq.app.person;

import java.time.LocalDate;

/** A validated flag on a person by a steward: its reason (trimmed) and the date it is in force until (inclusive). */
public record FlagChange(String sheetId, String user, String reason, LocalDate until) {
}
