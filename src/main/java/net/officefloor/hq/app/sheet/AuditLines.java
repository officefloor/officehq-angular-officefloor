package net.officefloor.hq.app.sheet;

/** Builds an audit record: the event, then sheet= and by=, then the fields, separated by single spaces. */
final class AuditLines {
    private AuditLines() {
    }

    static String line(String event, String sheetId, String user, String... fields) {
        StringBuilder line = new StringBuilder(event).append(" sheet=").append(sheetId).append(" by=")
                .append(user == null ? "" : user.trim());
        for (String field : fields) {
            line.append(' ').append(field);
        }
        return line.toString();
    }
}
