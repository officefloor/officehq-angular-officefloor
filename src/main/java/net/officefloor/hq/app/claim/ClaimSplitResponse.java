package net.officefloor.hq.app.claim;

/** A split as the screen receives it: the original claim as it is now and the new claim split off it. */
public record ClaimSplitResponse(ClaimResponse original, ClaimResponse created) {
    public static ClaimSplitResponse from(ClaimSplit s) {
        return new ClaimSplitResponse(ClaimResponse.from(s.original()), ClaimResponse.from(s.created()));
    }
}
