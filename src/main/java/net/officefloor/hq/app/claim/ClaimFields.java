package net.officefloor.hq.app.claim;

import java.math.BigDecimal;
import java.time.LocalDate;

/** A claim's fields once validated; date is null when it is to default to the sheet's today. */
public record ClaimFields(BigDecimal amount, LocalDate date, String note) {
}
