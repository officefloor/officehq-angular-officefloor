package net.officefloor.hq.app.claim;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;

/** The claims selected for a bulk action, found and put in list order (people in their list positions, newest claim first). */
public final class BulkClaims {
    private BulkClaims() {
    }

    /** The selected claims that exist, in list order, and how many selected ids name no claim. */
    public record Selection(List<Claim> found, int missing) {
    }

    public static Selection inListOrder(String sheetId, List<String> claimIds, ClaimRepository claims,
            net.officefloor.hq.app.person.PersonRepository people) {
        List<Claim> found = new ArrayList<>();
        int missing = 0;
        for (String raw : new LinkedHashSet<>(claimIds)) {
            Claim claim = null;
            try {
                claim = claims.find(sheetId, Long.parseLong(raw == null ? "" : raw.trim())).orElse(null);
            } catch (NumberFormatException e) {
                // not a claim id: refused
            }
            if (claim == null) {
                missing++;
            } else {
                found.add(claim);
            }
        }
        java.util.Map<Long, Integer> place = new java.util.HashMap<>();
        List<Long> order = people.orderedIds(sheetId);
        for (int i = 0; i < order.size(); i++) place.put(order.get(i), i);
        found.sort(Comparator.<Claim>comparingInt(c -> place.getOrDefault(c.personId(), Integer.MAX_VALUE))
                .thenComparingLong(Claim::personId)
                .thenComparing(Comparator.comparingLong(Claim::listed).reversed()));
        return new Selection(found, missing);
    }
}
