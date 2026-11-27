package net.officefloor.hq.app.sheet;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.officefloor.hq.app.Audit;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * A claim's timeline: the sheet's audit lines about the claim, newest first, exactly as the audit file holds
 * them. A numbered claim's lines are those carrying {@code number=<its number>}; a claim with no number has the
 * lines carrying no number that name its person, amount and date together. Reads the file; nothing is saved and
 * nothing is audited.
 */
public class ShowClaimTimeline {

    /** A {@code key=value} field; its value runs to the next {@code key=} field or the end. */
    private static final Pattern FIELD = Pattern.compile("(?<= )([A-Za-z][A-Za-z0-9_-]*)=(.*?)(?= [A-Za-z][A-Za-z0-9_-]*=|$)");

    public void show(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId, Audit audit,
            SheetStore store, ObjectResponse<AuditViewResponse> response) throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        long cid = Claims.id(claimId, "No such claim on this sheet.");
        store.ensure(id);
        if (store.claimStatus(id, cid) == null) {
            throw new InvalidSheetException("No such claim on this sheet.");
        }
        String number = store.claimNumber(id, cid);
        SheetStore.ClaimFacts facts = number == null ? store.claimFacts(id, cid) : null;
        List<String> lines = new ArrayList<>();
        for (String line : audit.linesFor(id)) {
            Map<String, String> fields = fields(line);
            boolean about = number != null
                    ? number.equals(fields.get("number"))
                    : !fields.containsKey("number") && facts.person().trim().equals(trim(fields.get("person")))
                            && facts.amount().equals(fields.get("amount")) && facts.date().equals(fields.get("date"));
            if (about) {
                lines.add(line);
            }
        }
        Collections.reverse(lines);
        response.send(new AuditViewResponse(lines));
    }

    private static String trim(String s) {
        return s == null ? null : s.trim();
    }

    /** The line's fields after its event; the first occurrence of a key wins. */
    private static Map<String, String> fields(String line) {
        Map<String, String> out = new HashMap<>();
        Matcher m = FIELD.matcher(line);
        while (m.find()) {
            out.putIfAbsent(m.group(1), m.group(2));
        }
        return out;
    }
}
