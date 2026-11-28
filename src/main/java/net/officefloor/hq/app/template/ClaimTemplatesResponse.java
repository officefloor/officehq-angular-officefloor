package net.officefloor.hq.app.template;

import java.util.List;

/** The sheet's claim templates, by name. */
public record ClaimTemplatesResponse(List<ClaimTemplate> templates) {
}
