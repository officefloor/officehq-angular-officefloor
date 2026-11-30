package net.officefloor.hq.app.plan;

import java.math.BigDecimal;
import java.time.LocalDate;

/** A checked plan to add: every N days (every), or monthly on a day of the month (day); exactly one is set; target is the descendant sheet its claims go to (null for its own sheet). */
public record ValidPlan(String sheetId, String user, BigDecimal amount, LocalDate start, Integer every, Integer day, LocalDate end, String target) {
}
