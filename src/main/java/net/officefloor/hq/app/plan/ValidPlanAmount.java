package net.officefloor.hq.app.plan;

import java.math.BigDecimal;

/** A validated change of a plan's amount. */
public record ValidPlanAmount(String user, BigDecimal amount) {
}
