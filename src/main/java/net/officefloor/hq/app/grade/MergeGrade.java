package net.officefloor.hq.app.grade;

import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.Rollup;
import net.officefloor.hq.app.person.InvalidPersonException;
import net.officefloor.hq.app.person.PersonConflictException;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.person.PersonResponse;
import net.officefloor.hq.app.person.PersonEdits;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/**
 * Records the merge, then gives each person on the merged grade, in list order, the other grade from the
 * sheet's today exactly as the person form would: the same save, then its PERSON_EDITED line and the
 * figures it moved; then the figures the merge as a whole moved.
 */
public class MergeGrade {
    public void merge(@Val ValidGradeMerge merge, PersonRepository repository, Audit audit, Rollup rollup,
            Out<GradeMerged> result) throws InvalidGradeException {
        audit.record("GRADE_MERGED sheet=" + merge.sheetId() + " by=" + merge.user() + " from=" + merge.from()
                + " into=" + merge.into());
        var before = rollup.reported(merge.sheetId());
        List<PersonResponse> changed = new ArrayList<>();
        try {
            for (ValidGradeMerge.Edit edit : merge.edits()) {
                changed.add(PersonEdits.edit(edit.request(), edit.person(), repository, audit, rollup));
            }
        } catch (InvalidPersonException ex) {
            throw new InvalidGradeException(ex.getMessage());
        } catch (PersonConflictException ex) {
            throw new InvalidGradeException("Someone else changed a person on this grade: load the sheet again.");
        }
        // the merge is retroactive: every grade record of theirs on the merged grade becomes the other
        for (ValidGradeMerge.Edit edit : merge.edits()) {
            repository.regradeAll(merge.sheetId(), edit.person().id(), merge.from(), merge.into(), merge.user());
        }
        // then the figures the merge as a whole moved
        if (!changed.isEmpty()) rollup.recordSince(merge.sheetId(), merge.user(), before);
        result.set(new GradeMerged(merge.from(), merge.into(), changed.size(), changed));
    }
}
