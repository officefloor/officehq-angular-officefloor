package net.officefloor.hq.app.statement;

import java.util.List;

/** A person's statements as the screen shows them: how many were taken, and the last one's
 *  due-total (two decimals or n/a) and date (yyyy-mm-dd); both null when none was taken. {@code lines}
 *  lists every statement still standing, oldest first (by date, then as taken). */
public record StatementSummary(long personId, long count, String dueTotal, String date, List<Line> lines)
        implements java.io.Serializable {

    /** One statement: the date it was taken on (yyyy-mm-dd) and its due-total (two decimals or n/a). */
    public record Line(String date, String dueTotal) implements java.io.Serializable {
    }

    public StatementSummary {
        lines = lines == null ? List.of() : List.copyOf(lines);
    }
}
