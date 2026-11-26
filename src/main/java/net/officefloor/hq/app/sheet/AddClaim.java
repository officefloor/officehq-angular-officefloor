package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;
import java.time.LocalDate;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Add a claim to a person. A bad amount or date, or an unknown person, is refused and nothing changes. */
public class AddClaim {
    public void add(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @RequestBody ClaimRequest request, SheetStore store, Out<SheetResponse> sheet)
            throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        long pid = Claims.id(personId, "No such person on this sheet.");
        BigDecimal amount = Claims.amount(request);
        String note = Claims.note(request);
        store.ensure(id);
        LocalDate date = Claims.date(request, store.today(id));
        if (!store.addClaim(id, pid, amount, date, note)) {
            throw new InvalidSheetException("No such person on this sheet.");
        }
        sheet.set(SheetResponse.of(id, store));
    }
}
