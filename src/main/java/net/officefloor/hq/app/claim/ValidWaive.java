package net.officefloor.hq.app.claim;

import java.time.LocalDate;

/** A checked waiver of a claim's late charge: by a steward, on the sheet's today. */
public record ValidWaive(String sheetId, String user, LocalDate today) {
}
