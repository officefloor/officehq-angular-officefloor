package net.officefloor.hq.app.columns;

import java.util.List;

/** The people-list columns the signed-in user has switched off on a sheet. */
public record UserColumns(List<String> hidden) {
}
