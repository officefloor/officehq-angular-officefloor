package net.officefloor.hq.app.sheet;

import java.util.List;

/** The people-list columns a user switched off on their screen; every other column is shown. */
public record UserColumns(List<String> hidden) {

    /** The people-list columns a user may switch off, in the order the list shows them. */
    public static final List<String> CHOICES = List.of("aliases", "terms", "contact", "claimed", "due-total",
            "statement-count", "stated-total", "statement-date", "retired", "hold", "overdue-count", "overdue-total",
            "patrons", "backing", "excess");
}
