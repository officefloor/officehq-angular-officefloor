package net.officefloor.hq.app.sheet;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.officefloor.hq.app.Audit;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * The audit viewer: the sheet's audit lines exactly as the audit file holds them, newest first. With a name
 * filter only the lines carrying {@code name=<name>} or {@code person=<name>}, names compared with case and
 * surrounding spaces ignored, followed by the matching lines of the sheet's descendants
 * (each sheet's lines newest first, sheets by id); when
 * that person was transferred in, followed by the lines about them on the sheet they came from (newest first). Reads the file; nothing is saved and nothing is audited.
 */
public class ShowAudit {

    /** A field {@code name=} or {@code person=}; its value runs to the next {@code key=} field or the end. */
    private static final Pattern NAME_FIELD = Pattern.compile("(?<= )(?:name|person)=(.*?)(?= [A-Za-z][A-Za-z0-9_-]*=|$)");

    public void show(@PathVariable("sheetId") String sheetId,
            @RequestParam(name = "filter", required = false) String filter, Audit audit, SheetStore store,
            ObjectResponse<AuditViewResponse> response) throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        String want = filter == null ? "" : filter.trim().toLowerCase(Locale.ROOT);
        List<String> lines = new ArrayList<>();
        for (String line : audit.linesFor(id)) {
            if (want.isEmpty() || about(line, want)) {
                lines.add(line);
            }
        }
        Collections.reverse(lines);
        // filtered by a name: then the matching lines of the sheet's descendants, each newest first, sheets by id
        if (!want.isEmpty()) {
            java.util.TreeSet<String> descendants = new java.util.TreeSet<>();
            java.util.ArrayDeque<String> queue = new java.util.ArrayDeque<>(store.children(id));
            while (!queue.isEmpty()) {
                String child = queue.poll();
                if (!child.equals(id) && descendants.add(child)) {
                    queue.addAll(store.children(child));
                }
            }
            for (String child : descendants) {
                List<String> theirs = new ArrayList<>();
                for (String line : audit.linesFor(child)) {
                    if (about(line, want)) {
                        theirs.add(line);
                    }
                }
                Collections.reverse(theirs);
                lines.addAll(theirs);
            }
        }
        // a person transferred in: after this sheet's lines, the lines about them on the sheet they came from
        String origin = want.isEmpty() ? null : store.originOf(id, want);
        if (origin != null && !origin.equals(id)) {
            List<String> from = new ArrayList<>();
            for (String line : audit.linesFor(origin)) {
                if (about(line, want)) {
                    from.add(line);
                }
            }
            Collections.reverse(from);
            lines.addAll(from);
        }
        response.send(new AuditViewResponse(lines));
    }

    private static boolean about(String line, String want) {
        Matcher m = NAME_FIELD.matcher(line);
        while (m.find()) {
            if (m.group(1).trim().toLowerCase(Locale.ROOT).equals(want)) {
                return true;
            }
        }
        return false;
    }
}
