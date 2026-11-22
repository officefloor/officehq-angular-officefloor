package net.officefloor.hq.app.claim;

import java.time.LocalDate;

/** A validated deferral of a claim. */
public record ClaimDeferChange(String sheetId, String user, LocalDate until) {
}
