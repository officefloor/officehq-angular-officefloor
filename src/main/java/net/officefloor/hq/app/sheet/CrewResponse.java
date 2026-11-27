package net.officefloor.hq.app.sheet;

import java.util.List;

/**
 * A crew on the sheet: its name, its lead (id and name; null and blank when its lead has left the sheet), its members in the order added and its due-total: the
 * lead's and the members' due-totals added up (those with none, n/a, skipped), two decimals.
 */
public record CrewResponse(String name, Long leadId, String lead, List<CrewMemberResponse> members, String dueTotal) {

    CrewResponse withDueTotal(String dueTotal) {
        return new CrewResponse(name, leadId, lead, members, dueTotal);
    }
}
