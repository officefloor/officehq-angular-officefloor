package net.officefloor.hq.app.sheet;

import java.util.List;

/** The tree search's lines, each {@code <sheet id> <name> <due-total>}. */
public record SearchResponse(List<String> lines) {
}
