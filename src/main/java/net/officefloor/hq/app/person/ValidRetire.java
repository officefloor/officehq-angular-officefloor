package net.officefloor.hq.app.person;

import java.time.LocalDate;

/** A checked retirement of a person: the date they are retired from. */
public record ValidRetire(String sheetId, String user, LocalDate from) {
}
