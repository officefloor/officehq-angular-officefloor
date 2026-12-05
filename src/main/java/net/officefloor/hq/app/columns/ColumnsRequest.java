package net.officefloor.hq.app.columns;

import java.util.List;

/** The columns a user switches off. */
public record ColumnsRequest(List<String> hidden) {
}
