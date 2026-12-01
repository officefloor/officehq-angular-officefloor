package net.officefloor.hq.app.columns;

import java.util.List;

/** Body of a change to a user's people-list columns: those switched off. */
public record UserColumnsRequest(List<String> hidden) {
}
