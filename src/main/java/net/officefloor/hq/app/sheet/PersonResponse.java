package net.officefloor.hq.app.sheet;

import java.util.List;

/** A person on a sheet, with their claims (newest first) and claimed (the sum of their amounts). */
public record PersonResponse(long id, String name, String grade, String claimed, List<ClaimResponse> claims) {
}
