package net.officefloor.hq.app.claim;

/** A claim's external reference: trimmed, blank for none, unique on its sheet without regard to case. */
public final class ClaimRefs {
    private ClaimRefs() {
    }

    static final int REF_MAX = 200;

    /** A reference as given: trimmed, null when blank. Refused when too long. */
    public static String ref(String text) throws InvalidClaimException {
        String ref = text == null ? "" : text.trim();
        if (ref.isEmpty()) {
            return null;
        }
        if (ref.length() > REF_MAX) {
            throw new InvalidClaimException("The reference is too long.");
        }
        return ref;
    }

    /** Refuse a reference another claim on the sheet (any but {@code except}) already carries. */
    public static void refuseTakenRef(ClaimRepository claims, String sheetId, String ref, long except)
            throws InvalidClaimException {
        if (ref != null && claims.refTaken(sheetId, ref, except)) {
            throw new InvalidClaimException(refUsed(ref));
        }
    }

    public static String refUsed(String ref) {
        return "The reference " + ref + " is already used on the sheet.";
    }

    /** The fields of a CLAIM_ADDED record: person, amount, date, and ref when the claim has one. */
    public static String[] addedFields(String name, ClaimResponse added) {
        return added.ref() == null
                ? new String[] { "person=" + name, "amount=" + added.amount(), "date=" + added.date() }
                : new String[] { "person=" + name, "amount=" + added.amount(), "date=" + added.date(),
                        "ref=" + added.ref() };
    }
}
