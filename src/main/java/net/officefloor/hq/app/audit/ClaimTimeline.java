package net.officefloor.hq.app.audit;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.claim.Claim;
import net.officefloor.hq.app.claim.ClaimStore;
import net.officefloor.hq.app.claim.InvalidClaimException;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * GET /api/sheets/{sheetId}/claims/{claimId}/timeline: the sheet's audit lines about one claim,
 * newest first, exactly as the file holds them. For a claim with a number: the lines carrying
 * number=&lt;its number&gt;. For a claim with no number: the lines carrying no number that name its
 * person, amount and date together (person=, amount=, date=).
 */
public class ClaimTimeline {

    /** Where a field starts: a space before a key=. A value runs up to the next field. */
    private static final Pattern FIELD = Pattern.compile(" (?=[A-Za-z][A-Za-z0-9_-]*=)");

    public void timeline(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            ClaimStore store, Audit audit, ObjectResponse<List<String>> response) throws InvalidClaimException {
        String sheet = sheetId == null ? "" : sheetId.trim();
        long id;
        try {
            id = Long.parseLong(claimId == null ? "" : claimId.trim());
        } catch (NumberFormatException e) {
            throw new InvalidClaimException("No such claim on this sheet.");
        }
        Claim claim = store.find(sheet, id);
        if (claim == null) throw new InvalidClaimException("No such claim on this sheet.");
        String number = claim.number();
        String person = store.personName(sheet, claim.personId());
        List<String> out = new ArrayList<>();
        for (String line : audit.lines(sheet)) {
            Map<String, String> f = fields(line);
            boolean about = number != null
                    ? number.equals(f.get("number"))
                    : !f.containsKey("number") && person != null && person.equals(f.get("person"))
                            && claim.amount().equals(f.get("amount")) && claim.date().equals(f.get("date"));
            if (about) out.add(line);
        }
        java.util.Collections.reverse(out);
        response.send(out);
    }

    private static Map<String, String> fields(String line) {
        Map<String, String> out = new HashMap<>();
        for (String field : FIELD.split(line)) {
            int eq = field.indexOf('=');
            if (eq > 0) out.putIfAbsent(field.substring(0, eq), field.substring(eq + 1).trim());
        }
        return out;
    }
}
