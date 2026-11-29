package net.officefloor.hq.app.claim;

import java.time.LocalDate;

/** A checked reminder of a claim: on the sheet's today. */
public record ValidRemind(String sheetId, String user, LocalDate today) {
}
