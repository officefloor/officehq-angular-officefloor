package net.officefloor.hq.app.plan;

import java.math.BigDecimal;
import java.time.LocalDate;

/** A validated plan add; {@code start} null: the sheet's today; exactly one of {@code every} and
 *  {@code day} (monthly on that day of the month) is set; {@code targetSheet} (null: none) a descendant sheet to make its claims on. */
public record PlanChange(String sheetId, String user, BigDecimal amount, LocalDate start, Integer every, Integer day, LocalDate end, String targetSheet) {
}
