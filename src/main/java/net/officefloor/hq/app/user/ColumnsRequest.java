package net.officefloor.hq.app.user;

import java.util.List;

/** Request body to choose the people-list columns the user's screen hides. */
public record ColumnsRequest(List<String> hidden) {
}
