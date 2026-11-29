package net.officefloor.hq.app.claim;

import java.util.List;

/** A checked paste: one line per claim to add, in the order pasted. */
public record ValidPaste(List<Line> lines) {

    /** A checked line: the person it is for, the claim's values and the date it takes. */
    public record Line(net.officefloor.hq.app.person.Person person, ValidClaim claim, java.time.LocalDate date) {
    }
}
