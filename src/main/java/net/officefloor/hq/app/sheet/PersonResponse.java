package net.officefloor.hq.app.sheet;

import java.util.List;

/**
 * A person on a sheet, with their claims (newest first), claimed (the sum of their OPEN and SETTLED claims' amounts) and dueTotal
 * (the sum of their OPEN and SETTLED claims' rounded dues; null when their grade has no rate today and no
 * settled claim keeps a due).
 */
public record PersonResponse(long id, String name, String grade, String claimed, String dueTotal,
        List<ClaimResponse> claims, long version) {
}
