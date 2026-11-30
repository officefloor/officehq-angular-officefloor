package net.officefloor.hq.app.claim;

import java.time.LocalDate;

/** A checked due-by set: on a loaded sheet, by a signed-in steward, to the new due-by. */
public record ValidDueBySet(String sheetId, String user, LocalDate dueBy) {
}
