package net.officefloor.hq.app.claim;

/** Reads an id from a path. */
final class ClaimIds {
    private ClaimIds() {
    }

    static long parse(String value, String refusal) throws InvalidClaimException {
        try {
            return Long.parseLong(value == null ? "" : value.trim());
        } catch (NumberFormatException e) {
            throw new InvalidClaimException(refusal);
        }
    }
}
