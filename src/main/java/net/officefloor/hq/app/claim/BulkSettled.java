package net.officefloor.hq.app.claim;

import java.util.List;

/** The result of a bulk settle: how many were settled (or left pending) and refused, and those claims as stored now. */
public record BulkSettled(int settled, int refused, List<ClaimResponse> claims) {
}
