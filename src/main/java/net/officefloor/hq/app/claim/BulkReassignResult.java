package net.officefloor.hq.app.claim;

import java.util.List;

/** The answer to a bulk reassign: how many were moved and refused, and the claims moved. */
public record BulkReassignResult(int reassigned, int refused, List<Claim> claims) {
}
