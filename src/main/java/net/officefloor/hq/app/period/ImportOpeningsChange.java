package net.officefloor.hq.app.period;

import java.math.BigDecimal;
import java.util.List;
import net.officefloor.hq.app.person.Person;

/** Checked opening-balance lines from a paste, in the order given. */
public record ImportOpeningsChange(String sheetId, String user, List<Line> lines) {
    /** A checked line: the person, the period's name and the amount to add. */
    public record Line(Person person, String period, BigDecimal amount) {
    }
}
