package net.officefloor.hq.app.plan;

import java.math.BigDecimal;
import java.time.LocalDate;

/** A checked plan to add. */
public record ValidPlan(String sheetId, String user, BigDecimal amount, LocalDate start, int every, LocalDate end) {
}
