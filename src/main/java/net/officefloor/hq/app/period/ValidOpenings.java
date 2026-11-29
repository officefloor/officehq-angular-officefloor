package net.officefloor.hq.app.period;

import java.math.BigDecimal;
import java.util.List;

/** A checked openings paste: one line per opening to add, in the order pasted. */
public record ValidOpenings(String sheetId, String user, List<Line> lines) {

    /** A checked line: the person and period it is for and the amount to add. */
    public record Line(net.officefloor.hq.app.person.Person person, Period period, BigDecimal amount) {
    }
}
