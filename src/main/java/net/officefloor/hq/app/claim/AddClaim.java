package net.officefloor.hq.app.claim;

import java.math.BigDecimal;
import java.time.LocalDate;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.Rollup;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Add a claim to a person on the sheet. A refused add writes nothing. */
public class AddClaim {
    public void add(@PathVariable("sheetId") String sheetId, @RequestBody ClaimRequest request,
            SheetRepository sheets, ClaimRepository claims, PeriodRepository periods, PersonRepository people, Audit audit, Rollup rollup,
            net.officefloor.hq.app.setting.SettingRepository settings, ObjectResponse<ClaimResponse> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        String by = SheetIds.user(request == null ? null : request.by());
        settings.refuseViewer(id, by);
        LocalDate today = sheets.today(id);
        if (today == null) throw new InvalidSheetException("Load the sheet first.");
        LocalDate entryDate = settings.entryDate(id, today);
        Long personId = request == null ? null : request.personId();
        String personName = personId == null ? null : claims.personName(id, personId);
        if (personName == null) throw new InvalidSheetException("No such person.");
        BigDecimal amount = ClaimFields.amount(request);
        LocalDate date = ClaimFields.date(request, entryDate);
        String note = ClaimFields.note(request);
        String corrects = ClaimFields.corrects(request, amount, id, personId, claims);
        String ref = ClaimFields.ref(request == null ? null : request.ref(), id, null, claims);
        java.util.List<String> tags = ClaimFields.tags(request == null ? null : request.tags());
        LocalDate dueBy = claims.dueByFor(id, personId, date);
        periods.requireOpen(id, dueBy);
        people.requireNotRetiredOn(id, personId, date);
        Rollup.Snapshot figuresBefore = rollup.snapshot(id);
        long claimId = claims.add(id, personId, amount, date, note, corrects, ref);
        if (!tags.isEmpty()) claims.setTags(id, claimId, tags);
        audit.record("CLAIM_ADDED sheet=" + id + " by=" + by + " person=" + personName
                + " amount=" + amount.toPlainString() + " date=" + date + ClaimFields.refAudit(ref) + ClaimFields.tagsAudit(tags));
        if (periods.softClosedOn(id, dueBy)) {
            claims.markLateEntry(id, claimId);
            audit.record("LATE_ENTRY sheet=" + id + " by=" + by + " person=" + personName
                    + " amount=" + amount.toPlainString() + " date=" + date);
        }
        rollup.report(id, by, figuresBefore);
        claims.log(id, claimId, "DRAFT", by, today, rollup.dueText(id, claimId));
        ClaimResponse added = claims.find(id, claimId);
        response.send(added != null ? added : new ClaimResponse(claimId, personId, amount.toPlainString(), date.toString(), note, "DRAFT", null, null, null, corrects));
    }
}
