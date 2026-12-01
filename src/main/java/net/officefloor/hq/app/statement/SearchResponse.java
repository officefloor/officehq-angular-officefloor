package net.officefloor.hq.app.statement;

/** The search lines over a sheet's tree, each "<sheet id> <name> <due-total>". */
public record SearchResponse(java.util.List<String> lines) {
}
