package net.officefloor.hq.app.sheet;

import java.util.Map;

/** A sheet's consolidated figures over itself and all its descendants: peopleCount (everyone on
 *  them, retired included), dueTotal and overdueTotal (each sheet's figure as that sheet shows it,
 *  added up, two decimals), gradeDueTotals (per grade A, B, C: the due-totals of the people on that
 *  grade, retired people left out, skipping n/a, added up, two decimals) and statusCounts (per claim
 *  status: how many claims have it). */
public record ConsolidatedResponse(int peopleCount, String dueTotal, String overdueTotal,
        Map<String, String> gradeDueTotals, Map<String, Integer> statusCounts) {
}
