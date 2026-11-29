package net.officefloor.hq.app.claim;

import java.util.Locale;

/** The kind of a proof added to a claim: a receipt (when none is chosen) or a photo. */
public enum ProofKind {
    RECEIPT, PHOTO;

    /** The kind as the screen and the audit file name it. */
    public String label() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** The kind named (any case, trimmed), or null when it names no kind. */
    public static ProofKind parse(String text) {
        if (text == null) return null;
        String t = text.trim().toLowerCase(Locale.ROOT);
        for (ProofKind k : values()) {
            if (k.label().equals(t)) return k;
        }
        return null;
    }
}
