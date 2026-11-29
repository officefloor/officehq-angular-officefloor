package net.officefloor.hq.app.claim;

import java.time.LocalDate;

/** A checked deferral of a claim: until a date after the sheet's today. */
public record ValidDefer(String sheetId, String user, LocalDate until) {
}
