package net.officefloor.hq.app.sheet;

import java.util.List;

/**
 * A person on a sheet, with their claims (newest first), claimed (the sum of their OPEN and SETTLED claims' amounts) and dueTotal
 * (claimed at their grade's rate; null when that grade has no rate).
 */
public record PersonResponse(long id, String name, String grade, String claimed, String dueTotal,
        List<ClaimResponse> claims) {
}
