package net.officefloor.hq.app.plan;

import java.math.BigDecimal;

/** A validated change of a plan's amount. */
public record PlanAmountChange(String sheetId, String user, long planId, BigDecimal amount) {
}
