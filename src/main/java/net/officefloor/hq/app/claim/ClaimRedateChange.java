package net.officefloor.hq.app.claim;

import java.time.LocalDate;

/** A validated re-dating of a claim. */
public record ClaimRedateChange(String sheetId, String user, LocalDate date) {
}
