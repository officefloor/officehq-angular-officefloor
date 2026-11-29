package net.officefloor.hq.app.claim;

import java.util.List;

/** The result of a bulk re-date: how many were re-dated and refused, and the re-dated claims as stored now. */
public record BulkRedated(int redated, int refused, List<ClaimResponse> claims) {
}
