package net.officefloor.hq.app.consolidated;

/**
 * A sheet's due-totals per grade as its summary shows them (people not retired, on that grade on the
 * sheet's today; two decimals), and whether the sheet exists (ever loaded); none when it does not.
 */
public record GradeDuesResponse(boolean exists, java.util.Map<String, String> gradeDueTotals) {
}
