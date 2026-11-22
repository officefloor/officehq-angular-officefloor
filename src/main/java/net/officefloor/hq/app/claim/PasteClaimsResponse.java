package net.officefloor.hq.app.claim;

import java.util.List;

/** A paste as the screen receives it: how many claims were added, and the claims. */
public record PasteClaimsResponse(int added, List<ClaimResponse> claims) {
    public static PasteClaimsResponse from(PastedClaims p) {
        return new PasteClaimsResponse(p.claims().size(), p.claims().stream().map(ClaimResponse::from).toList());
    }
}
