package net.officefloor.hq.app.sheet;

import java.util.Map;

/** A sheet's summary due-total per grade (retired people excluded, n/a skipped), two decimals each;
 *  exists is false (and totals empty) when the sheet was never used. */
public record GradeTotalsResponse(boolean exists, Map<String, String> totals) {
}
