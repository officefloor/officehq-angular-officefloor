package net.officefloor.hq.app.columns;

import java.util.List;

/** Body of choosing columns: the ones to switch off (every other column is shown). */
public record ColumnsRequest(List<String> hidden) {
}
