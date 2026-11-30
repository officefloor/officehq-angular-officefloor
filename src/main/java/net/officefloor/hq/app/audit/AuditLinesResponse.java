package net.officefloor.hq.app.audit;

import java.util.List;

/** The audit lines of a sheet, newest first, exactly as the audit file holds them. */
public record AuditLinesResponse(List<String> lines) {
}
