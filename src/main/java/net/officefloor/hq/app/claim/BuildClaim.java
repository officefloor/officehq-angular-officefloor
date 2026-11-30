package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import net.officefloor.hq.app.person.PersonNotFoundException;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.sheet.SheetNotFoundException;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

public class BuildClaim {
    public void build(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @Val ValidClaim request, SheetRepository sheets, PersonRepository people, ClaimRepository claims,
            Out<ClaimResponse> claim) throws SheetNotFoundException, PersonNotFoundException {
        String id = sheetId.trim();
        LocalDate today = sheets.today(id).orElseThrow(() -> new SheetNotFoundException(id));
        long pid;
        try {
            pid = Long.parseLong(personId.trim());
        } catch (NumberFormatException e) {
            throw new PersonNotFoundException(id, personId);
        }
        if (!people.exists(id, pid)) {
            throw new PersonNotFoundException(id, personId);
        }
        LocalDate date = request.date() == null ? today : request.date();
        claim.set(claims.add(id, pid, request.amount(), date, request.note()));
    }
}
