package net.officefloor.hq.app.plan;

import java.math.BigDecimal;
import java.time.LocalDate;

/** A validated plan add; {@code start} null: the sheet's today. */
public record PlanChange(String sheetId, String user, BigDecimal amount, LocalDate start, int every, LocalDate end) {
}
