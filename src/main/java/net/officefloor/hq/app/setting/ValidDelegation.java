package net.officefloor.hq.app.setting;

import java.time.LocalDate;

/** A checked delegation: the steward who delegates, the sheet, the user delegated to and the inclusive range. */
public record ValidDelegation(String by, String sheetId, String user, LocalDate from, LocalDate to) {
}
