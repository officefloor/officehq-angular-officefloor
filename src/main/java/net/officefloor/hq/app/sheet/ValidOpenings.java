package net.officefloor.hq.app.sheet;

import java.util.List;

/** The lines of a paste of opening balances, each checked for its form. */
public record ValidOpenings(List<PastedOpening> lines) {
}
