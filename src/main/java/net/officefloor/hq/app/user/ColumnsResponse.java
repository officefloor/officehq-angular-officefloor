package net.officefloor.hq.app.user;

import java.util.List;

/** The people-list columns a user's screen hides. */
public record ColumnsResponse(String user, List<String> hidden) {
}
