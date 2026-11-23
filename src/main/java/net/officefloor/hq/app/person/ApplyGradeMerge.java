package net.officefloor.hq.app.person;

import java.time.LocalDate;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/**
 * Merge a grade into another: GRADE_MERGED, then everyone whose grade in force on the sheet's today is the merged
 * grade is given the other from the sheet's today, in list order, exactly as the person form would (keeping their
 * name, terms and contact), each with its PERSON_EDITED and rollup lines, and every grade record of theirs on the
 * merged grade becomes the other grade (retroactively, so all their claims use the other grade's rates, terms and
 * thresholds); then the rollup lines of the whole merge.
 */
public class ApplyGradeMerge {
    public void apply(@Val GradeMergeChange change, PersonRepository repository, SheetRepository sheets, Audit audit,
            Rollup rollup, Out<GradeMergeResponse> out) throws PersonConflictException {
        LocalDate today = sheets.find(change.sheetId()).orElseThrow().today();
        audit.record("GRADE_MERGED sheet=" + change.sheetId() + " by=" + change.user()
                + " from=" + change.from() + " into=" + change.into());
        Rollup.Snapshot before = rollup.snapshot(change.sheetId());
        int changed = 0;
        for (Person p : repository.list(change.sheetId())) {
            if (!change.from().equals(p.grade())) {
                continue;
            }
            Person current = repository.find(change.sheetId(), p.id()).orElseThrow();
            PersonChange edit = new PersonChange(change.sheetId(), change.user(), current.name(), change.into(),
                    today, null, current.terms(), current.contact());
            ApplyPerson.edit(edit, p.id(), current, repository, sheets, audit, rollup);
            // retroactive: every grade record of theirs on the merged grade becomes the other grade
            repository.regrade(p.id(), change.from(), change.into());
            changed++;
        }
        // and the merge's own rollup lines: whatever moved across the whole merge
        rollup.record(change.sheetId(), change.user(), before);
        out.set(new GradeMergeResponse(changed));
    }
}
