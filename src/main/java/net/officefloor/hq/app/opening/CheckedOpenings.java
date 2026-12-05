package net.officefloor.hq.app.opening;

import java.util.List;
import net.officefloor.hq.app.period.Period;
import net.officefloor.hq.app.person.Person;

/** The pasted opening balances, every line checked, in order. */
public record CheckedOpenings(List<Line> lines) {
    public record Line(Person person, Period period, long cents) {
    }
}
