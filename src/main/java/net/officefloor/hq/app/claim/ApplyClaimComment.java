package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.sheet.SheetNotFoundException;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/** Comments a claim: keeps the text with the user and the sheet's today, and writes COMMENT_ADDED. */
public class ApplyClaimComment {
    public void apply(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @Val ClaimComment comment, SheetRepository sheets, ClaimRepository claims, PersonRepository people,
            Audit audit, Out<ClaimResponse> claim) throws SheetNotFoundException, ClaimNotFoundException {
        String id = sheetId.trim();
        LocalDate today = sheets.today(id).orElseThrow(() -> new SheetNotFoundException(id));
        long cid;
        try {
            cid = Long.parseLong(claimId.trim());
        } catch (NumberFormatException e) {
            throw new ClaimNotFoundException(id, claimId);
        }
        ClaimResponse current = claims.find(id, cid).orElseThrow(() -> new ClaimNotFoundException(id, claimId));
        claims.comment(id, cid, comment.user(), today, comment.text());
        ClaimResponse changed = claims.find(id, cid).orElse(current);
        String name = people.name(id, changed.personId()).orElse("");
        List<String> fields = new ArrayList<>(
                List.of("person=" + name, "amount=" + changed.amount(), "date=" + changed.date()));
        if (changed.number() != null) {
            fields.add("number=" + changed.number());
        }
        fields.add("text=" + comment.text());
        audit.change("COMMENT_ADDED", id, comment.user(), fields.toArray(String[]::new));
        claim.set(changed);
    }
}
