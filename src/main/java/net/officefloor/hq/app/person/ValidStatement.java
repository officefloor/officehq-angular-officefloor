package net.officefloor.hq.app.person;

/** A checked statement of a person: taken as of the date, or now (null). */
public record ValidStatement(String sheetId, String user, java.time.LocalDate asOf) {

    public ValidStatement(String sheetId, String user) {
        this(sheetId, user, null);
    }
}
