package net.officefloor.hq.app.person;

import java.time.LocalDate;

/** A validated retirement of a person. {@code from} is null when the sheet's today applies. */
public record RetireChange(String sheetId, String user, LocalDate from) {
}
