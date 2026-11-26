package net.officefloor.hq.app.sheet;

import java.util.List;

/**
 * A crew of a sheet: its name, its lead (id and name shown as "name (grade in force today)"; both null once the lead has left the sheet), its members in the
 * order they were added, and its due-total: the lead's and the members' due-totals added up, n/a skipped, two decimals.
 */
public record Crew(String name, Long leadId, String lead, List<CrewMember> members, String dueTotal) {
}
