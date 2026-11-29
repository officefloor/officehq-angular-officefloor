package net.officefloor.hq.app.claim;

/** The rule of a claim's external reference: no two claims on a sheet carry the same one, compared without regard to case. */
final class References {
    private References() {
    }

    /** Refuses the reference (null for none) when another claim on the sheet (not the one with the id, null for none) carries it. */
    static void refuse(ClaimRepository repository, String sheetId, String ref, Long exceptId) throws InvalidClaimException {
        if (ref != null && repository.refUsed(sheetId, ref, exceptId)) {
            throw new InvalidClaimException(message(ref));
        }
    }

    static String message(String ref) {
        return "The reference " + ref + " is already used on this sheet.";
    }
}
