package net.officefloor.hq.app.claim;

import java.util.List;

/** The result of a bulk move: how many were moved and refused, and the moved claims as they now stand. */
public record BulkReassigned(int reassigned, int refused, List<Claim> claims) {
}
