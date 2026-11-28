package net.officefloor.hq.app.audit;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.claim.ClaimResponse;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * A claim's timeline: the sheet's audit lines about it, newest first, exactly as the file holds them. For
 * a claim with a number, the lines carrying number=&lt;its number&gt;; for a claim with none, the lines
 * (carrying no number) naming its person, amount and date together. It only reads the file.
 */
public class ViewClaimTimeline {

    /** A field: its value runs up to the next " key=" field or the end of the line. */
    private static final Pattern FIELD = Pattern.compile("(?:^| )([A-Za-z][\\w-]*)=(.*?)(?= [A-Za-z][\\w-]*=|$)");

    public void timeline(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            Audit audit, ClaimRepository claims, ObjectResponse<AuditViewResponse> response)
            throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        long cid;
        try {
            cid = Long.parseLong(claimId);
        } catch (NumberFormatException e) {
            throw new InvalidSheetException("No such claim.");
        }
        ClaimResponse claim = claims.find(id, cid);
        if (claim == null) throw new InvalidSheetException("No such claim.");
        String number = claim.number();
        String person = number == null ? claims.personName(id, claim.personId()) : null;
        List<String> lines = new ArrayList<>();
        for (String line : audit.linesFor(id)) {
            List<String[]> fields = fields(line);
            if (number != null) {
                if (has(fields, "number", number)) lines.add(line);
            } else if (person != null && !hasKey(fields, "number") && has(fields, "person", person)
                    && has(fields, "amount", claim.amount()) && has(fields, "date", claim.date())) {
                lines.add(line);
            }
        }
        Collections.reverse(lines);
        response.send(new AuditViewResponse(lines));
    }

    private static List<String[]> fields(String line) {
        List<String[]> out = new ArrayList<>();
        Matcher m = FIELD.matcher(line);
        while (m.find()) out.add(new String[] { m.group(1), m.group(2) });
        return out;
    }

    private static boolean has(List<String[]> fields, String key, String value) {
        for (String[] f : fields) if (f[0].equals(key) && f[1].equals(value)) return true;
        return false;
    }

    private static boolean hasKey(List<String[]> fields, String key) {
        for (String[] f : fields) if (f[0].equals(key)) return true;
        return false;
    }
}
