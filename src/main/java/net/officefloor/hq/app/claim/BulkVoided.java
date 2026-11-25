package net.officefloor.hq.app.claim;

import java.util.List;

/** The result of a bulk void: how many were voided and refused, and the voided claims as they now stand. */
public record BulkVoided(int voided, int refused, List<Claim> claims) {
}
