package net.officefloor.hq.app.person;

import java.time.LocalDate;

/** A validated request to take a person's statement on a sheet; {@code asOf} the date it is taken as of (null: now). */
public record StatementChange(String sheetId, String user, LocalDate asOf) {
    public StatementChange(String sheetId, String user) {
        this(sheetId, user, null);
    }
}
