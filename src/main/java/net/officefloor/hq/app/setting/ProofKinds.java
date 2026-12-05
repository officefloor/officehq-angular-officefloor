package net.officefloor.hq.app.setting;

import java.util.List;

/** The sheet's proof kinds once read and checked (not dated): each listed kind, in the order given; empty: none. */
public record ProofKinds(List<String> kinds) {
    /** The kinds comma separated ("" for none). */
    public String text() {
        return String.join(",", kinds);
    }
}
