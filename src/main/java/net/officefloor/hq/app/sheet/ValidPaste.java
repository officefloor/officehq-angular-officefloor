package net.officefloor.hq.app.sheet;

import java.util.List;

/** A validated paste of claims, in the order of its lines. */
public record ValidPaste(List<PastedClaim> lines) {
}
