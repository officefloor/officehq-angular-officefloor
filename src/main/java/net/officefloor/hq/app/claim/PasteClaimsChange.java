package net.officefloor.hq.app.claim;

import java.util.List;

/** A validated paste: each line's person name (trimmed) and claim, in the order pasted. */
public record PasteClaimsChange(String sheetId, String user, List<Line> lines) {
    public record Line(int number, String name, ClaimChange claim) {
    }
}
