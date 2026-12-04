package net.officefloor.hq.app.claim;

import java.util.List;

/** The answer to a bulk void: how many were voided and refused, and the claims voided. */
public record BulkVoidResult(int voided, int refused, List<Claim> claims) {
}
