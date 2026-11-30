package net.officefloor.hq.app.plan;

import java.math.BigDecimal;

/** A checked change of the plan's amount, by the user, of the person named. */
public record ValidPlanAmount(String sheetId, String user, BigDecimal amount, Plan plan, String personName) {
}
