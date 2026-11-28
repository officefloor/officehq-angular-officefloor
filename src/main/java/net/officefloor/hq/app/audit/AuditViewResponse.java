package net.officefloor.hq.app.audit;

import java.util.List;

/** The sheet's audit lines, newest first, exactly as the audit file holds them. */
public record AuditViewResponse(List<String> lines) {
}
