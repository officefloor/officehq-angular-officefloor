package net.officefloor.hq.app.columns;

import java.util.List;

/** The people-list columns a user has switched off. */
public record UserColumns(String user, List<String> hidden) {
    /** The people-list columns a user may switch off. */
    public static final List<String> CHOICES = List.of("claimed", "due-total", "statement-count", "stated-total",
            "statement-date", "overdue-count", "overdue-total", "patrons", "backing", "excess", "hold", "retired",
            "terms", "contact", "aliases");
}
