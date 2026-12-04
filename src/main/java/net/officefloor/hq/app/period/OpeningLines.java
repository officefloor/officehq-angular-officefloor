package net.officefloor.hq.app.period;

import java.util.List;

/** The pasted opening balance lines, in order, each of the right form. */
public record OpeningLines(List<OpeningLine> lines) {
}
