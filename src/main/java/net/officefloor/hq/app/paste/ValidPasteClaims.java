package net.officefloor.hq.app.paste;

import java.util.List;

/** A validated paste: the user trimmed and the lines in the order pasted. */
public record ValidPasteClaims(String user, List<PasteLine> lines) {
}
