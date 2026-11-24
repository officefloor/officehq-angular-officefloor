package net.officefloor.hq.app.claim;

/** The kinds a proof can be: receipt (the default when none is chosen) or photo. */
public final class ProofKind {

    public static final String RECEIPT = "receipt";
    public static final String PHOTO = "photo";

    private ProofKind() {
    }

    /** Whether {@code kind} is a proof kind. */
    public static boolean isKind(String kind) {
        return RECEIPT.equals(kind) || PHOTO.equals(kind);
    }
}
