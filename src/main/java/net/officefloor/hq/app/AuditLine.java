package net.officefloor.hq.app;

import jakarta.servlet.http.HttpServletRequest;

/** Builds an audit record: the event, then sheet= and by=, then the fields in order, single-spaced. */
public final class AuditLine {
    private AuditLine() {
    }

    /** The signed-in user, as the screen sends it in the X-User header. */
    public static String user(HttpServletRequest request) {
        String user = request.getHeader("X-User");
        return user == null ? "" : user.trim();
    }

    public static String of(String event, String sheetId, String user, String... fields) {
        StringBuilder line = new StringBuilder(event)
                .append(" sheet=").append(sheetId)
                .append(" by=").append(user == null ? "" : user.trim());
        for (String field : fields) {
            if (field == null) continue;
            line.append(' ').append(field);
        }
        return line.toString();
    }
}
