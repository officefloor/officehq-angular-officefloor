package net.officefloor.hq.app.sheet;

/** Builds an audit record: the event, then sheet= and by=, then the fields, separated by single spaces. */
final class AuditLines {
    private AuditLines() {
    }

    static String line(String event, String sheetId, String user, String... fields) {
        StringBuilder line = new StringBuilder(event).append(" sheet=").append(sheetId).append(" by=")
                .append(user == null ? "" : user.trim());
        for (String field : fields) {
            if (field == null) {
                continue; // an optional field that was not given
            }
            line.append(' ').append(field);
        }
        return line.toString();
    }

    /** The audit line about a claim: as {@link #line}, ending with number= when the claim has a number. */
    static String claimLine(String number, String event, String sheetId, String user, String... fields) {
        String line = line(event, sheetId, user, fields);
        return number == null ? line : line + " number=" + number;
    }
}
