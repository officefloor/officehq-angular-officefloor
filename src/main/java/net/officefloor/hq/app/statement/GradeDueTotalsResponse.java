package net.officefloor.hq.app.statement;

import java.util.Map;

/** A sheet's summary due-total per grade it has anyone on; {@code exists} false when there is no such sheet. */
public record GradeDueTotalsResponse(boolean exists, Map<String, String> dueTotals) {
}
