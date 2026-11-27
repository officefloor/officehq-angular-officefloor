package net.officefloor.hq.app.sheet;

import java.util.List;

/** The audit viewer's lines, newest first. */
public record AuditViewResponse(List<String> lines) {
}
