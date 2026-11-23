package net.officefloor.hq.app.audit;

import java.util.List;

/** The audit lines of a sheet shown by the audit viewer, newest first, exactly as the file holds them. */
public record AuditViewResponse(List<String> lines) {
}
