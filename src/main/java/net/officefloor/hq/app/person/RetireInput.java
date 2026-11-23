package net.officefloor.hq.app.person;

import java.time.LocalDate;
import net.officefloor.hq.app.sheet.Sheet;

/** A retirement's checked date; {@code from} is null when it takes the sheet's today. */
public record RetireInput(LocalDate from) {

    /** The retirement date: the one given, else the sheet's today. */
    public LocalDate fromOn(Sheet sheet) {
        return from != null ? from : sheet.getToday();
    }
}
