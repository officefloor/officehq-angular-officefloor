package net.officefloor.hq.app.claim;

import java.util.Locale;

/** The rule of a claim's external reference: no two claims of a sheet carry the same one, compared
 *  without regard to case. */
public final class ClaimRefs {

    private ClaimRefs() {
    }

    /** The reference as compared: lower case. */
    public static String key(String ref) {
        return ref.toLowerCase(Locale.ROOT);
    }

    public static String usedMessage(String ref) {
        return "The reference " + ref + " is already used on this sheet.";
    }

    /** Refuse {@code ref} (null: none) when a claim of the sheet other than {@code exceptId} carries it. */
    public static void refuseIfUsed(ClaimRepository repository, String sheetId, String ref, Long exceptId)
            throws InvalidClaimException {
        if (ref == null) {
            return;
        }
        boolean used = repository.findBySheetIdAndRefIgnoreCase(sheetId, ref).stream()
                .anyMatch(c -> exceptId == null || !c.getId().equals(exceptId));
        if (used) {
            throw new InvalidClaimException(usedMessage(ref));
        }
    }
}
