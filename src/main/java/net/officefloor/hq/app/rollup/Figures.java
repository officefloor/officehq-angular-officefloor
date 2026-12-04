package net.officefloor.hq.app.rollup;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * A sheet's figures at one moment: each person's claimed and due-total in cents (due null when n/a), by person
 * id in the order they were added, with their names, and the sheet's claimed-total and due-total.
 */
public record Figures(Map<Long, PersonFigures> people, long claimedTotal, long dueTotal) {

    /** One person's figures: their name, claimed in cents and due-total in cents (null when n/a). */
    public record PersonFigures(String name, long claimed, Long due) {
        boolean sameFiguresAs(PersonFigures other) {
            return other != null && claimed == other.claimed && java.util.Objects.equals(due, other.due);
        }
    }

    /** No people and nothing claimed or due. */
    public static Figures empty() {
        return new Figures(new LinkedHashMap<>(), 0, 0);
    }
}
