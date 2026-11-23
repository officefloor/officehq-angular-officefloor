package net.officefloor.hq.app.sheet;

/** A sheet's consolidated figures over itself and all its descendants: peopleCount (everyone on
 *  them, retired included), dueTotal and overdueTotal (each sheet's figure as that sheet shows it,
 *  added up, two decimals). */
public record ConsolidatedResponse(int peopleCount, String dueTotal, String overdueTotal) {
}
