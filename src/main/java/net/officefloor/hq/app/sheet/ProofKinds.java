package net.officefloor.hq.app.sheet;

import java.util.List;

/** The kinds a proof may be: receipt (the default) or photo. */
public final class ProofKinds {
    public static final String RECEIPT = "receipt";
    public static final String PHOTO = "photo";
    public static final List<String> ALL = List.of(RECEIPT, PHOTO);

    private ProofKinds() {
    }

    /** The kinds of a stored comma separated list (blank or null: none). */
    public static List<String> parse(String list) {
        if (list == null || list.isBlank()) {
            return List.of();
        }
        return java.util.Arrays.stream(list.split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList();
    }
}
