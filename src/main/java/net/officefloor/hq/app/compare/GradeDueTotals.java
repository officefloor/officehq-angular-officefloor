package net.officefloor.hq.app.compare;

/**
 * A sheet's due-total per grade, as its summary shows it: the due-totals of its people on that grade
 * (retired people left out, n/a adding nothing) added up, two decimals. exists is false (and the map empty)
 * for a sheet never loaded.
 */
public record GradeDueTotals(boolean exists, java.util.Map<String, String> gradeDueTotals) {
}
