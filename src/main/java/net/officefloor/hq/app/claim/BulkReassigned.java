package net.officefloor.hq.app.claim;

import java.util.List;

/** The result of a bulk move: how many were moved and refused, and the moved claims as stored now, in the order they moved. */
public record BulkReassigned(int reassigned, int refused, List<ClaimResponse> claims) {
}
