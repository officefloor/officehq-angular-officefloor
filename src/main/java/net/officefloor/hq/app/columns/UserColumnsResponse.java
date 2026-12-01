package net.officefloor.hq.app.columns;

import java.util.List;

/** A user's people-list columns as the screen uses them: those switched off. */
public record UserColumnsResponse(String user, List<String> hidden) {
}
