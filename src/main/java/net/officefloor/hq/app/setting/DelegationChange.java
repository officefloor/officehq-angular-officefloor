package net.officefloor.hq.app.setting;

import java.time.LocalDate;

/** A validated delegation of the steward role by a steward ({@code user}) to a user name, for an inclusive range. */
public record DelegationChange(String sheetId, String user, String name, LocalDate from, LocalDate to) {
}
