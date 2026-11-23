package net.officefloor.hq.app.claim;

import java.time.LocalDate;

/** A validated setting of a claim's due-by. */
public record ClaimDueByChange(String sheetId, String user, LocalDate dueBy) {
}
