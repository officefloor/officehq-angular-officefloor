package net.officefloor.hq.app.sheet;

import java.util.Map;

/** A sheet's consolidated figures over itself and all its descendants: peopleCount (everyone on
 *  them, retired included, counted once across the tree: people whose names or aliases match are one),
 *  dueTotal and overdueTotal (every person's figure over the tree, n/a skipped, added up leaving out the
 *  single highest and lowest when three or more, two decimals), gradeDueTotals (per grade A, B, C: the due-totals of the people on that
 *  grade, retired people left out, skipping n/a, added up, two decimals) and statusCounts (per claim
 *  status: how many claims have it) and overdueCount (each sheet's overdue count, as it shows it, added up), settledTotal, openTotal and cutTotal (every person's figure over the tree added up once,
 *  leaving out the single highest and lowest when three or more, two decimals). */
public record ConsolidatedResponse(int peopleCount, String dueTotal, String overdueTotal,
        Map<String, String> gradeDueTotals, Map<String, Integer> statusCounts, int overdueCount,
        String settledTotal, String openTotal, String cutTotal) {
}
