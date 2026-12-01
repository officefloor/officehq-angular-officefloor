package net.officefloor.hq.app.statement;

import java.util.List;

/** The lines comparing two snapshot dates, one per person in list order: "<name> <then> <now>", trimmed. */
public record SnapshotCompareResponse(List<String> lines) {
}
