package net.officefloor.hq.app.sheet;

import java.time.LocalDate;

/**
 * A sheet as stored. {@code today} is the sheet's own date, used in place of the real clock; an archived sheet can
 * no longer be changed.
 */
public record Sheet(String id, String createdBy, LocalDate today, boolean archived) {
}
