package net.officefloor.hq.app.claim;

import java.util.List;

/** The answer to a bulk re-date: how many were re-dated and refused, and the claims re-dated. */
public record BulkRedateResult(int redated, int refused, List<Claim> claims) {
}
