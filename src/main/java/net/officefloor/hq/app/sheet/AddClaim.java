package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;
import java.time.LocalDate;
import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/** Add a claim to a person. A bad amount or date, or an unknown person, is refused and nothing changes. */
public class AddClaim {
    public void add(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @RequestBody ClaimRequest request,
            @RequestHeader(name = "X-User", required = false) String user, SheetStore store, Audit audit,
            Out<SheetResponse> sheet)
            throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        Viewers.refuse(id, user, store);
        Archives.refuse(id, store);
        long pid = Claims.id(personId, "No such person on this sheet.");
        BigDecimal amount = Claims.amount(request);
        String note = Claims.note(request);
        String ref = Claims.ref(request);
        java.util.List<String> tags = Claims.tags(request);
        store.ensure(id);
        Rollup before = Rollup.of(id, store);
        LocalDate date = Claims.date(request, store.claimDefaultDate(id));
        store.checkOpenPeriod(id, store.dueByFor(id, pid, date));
        store.checkNotRetired(id, pid, date);
        synchronized (store) {
            String corrects = Claims.corrects(request, amount, id, pid, store);
            Claims.checkRef(id, ref, -1, store);
            if (!store.addClaim(id, pid, amount, date, note, corrects, user == null ? null : user.trim())) {
                throw new InvalidSheetException("No such person on this sheet.");
            }
            if (ref != null) {
                store.setNewestClaimRef(id, ref);
            }
            if (tags != null && !tags.isEmpty()) {
                store.setNewestClaimTags(id, tags);
            }
        }
        audit.record(AuditLines.line("CLAIM_ADDED", id, user, "person=" + store.personName(id, pid),
                "amount=" + amount.toPlainString(), "date=" + date, ref == null ? null : "ref=" + ref,
                tags == null || tags.isEmpty() ? null : "tags=" + String.join(",", tags)));
        Claims.lateEntry(id, user, store, audit, pid, store.personName(id, pid), amount, date);
        sheet.set(Rollup.record(before, id, user, store, audit));
    }
}
