package net.officefloor.hq.app.person;

import java.time.LocalDate;

/** A checked unretirement of a person: the day they are unretired on (the sheet's today). */
public record ValidUnretire(String sheetId, String user, LocalDate on) {
}
