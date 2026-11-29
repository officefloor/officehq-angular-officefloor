package net.officefloor.hq.app.claim;

import java.time.LocalDate;

/** A checked re-date of a claim: by a steward, to a well-formed date. */
public record ValidRedate(String sheetId, String user, LocalDate date) {
}
