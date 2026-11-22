package net.officefloor.hq.app.claim;

import java.math.BigDecimal;
import java.time.LocalDate;

/** A validated add or change of a claim. {@code date} is null when the sheet's today applies. */
public record ClaimChange(String sheetId, String user, BigDecimal amount, LocalDate date, String note) {
}
