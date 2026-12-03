package net.officefloor.hq.app.paste;

import java.util.List;

/** The pasted lines, in order, each checked by the claim form's rules. */
public record PasteLines(List<PasteLine> lines) {
}
