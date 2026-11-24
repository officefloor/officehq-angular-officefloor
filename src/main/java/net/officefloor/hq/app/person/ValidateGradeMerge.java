package net.officefloor.hq.app.person;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind the two grades of a merge; refuse an unknown grade, or the same grade twice, before anything is loaded. */
public class ValidateGradeMerge {

    public void validate(@RequestBody GradeMergeRequest request, Out<GradeMergeRequest> merge)
            throws InvalidPersonException {
        String from = request == null || request.from() == null ? "" : request.from().trim();
        String into = request == null || request.into() == null ? "" : request.into().trim();
        if (!PersonChecks.GRADES.contains(from) || !PersonChecks.GRADES.contains(into)) {
            throw new InvalidPersonException("The grade must be A, B or C.");
        }
        if (from.equals(into)) {
            throw new InvalidPersonException("A grade cannot be merged into itself.");
        }
        merge.set(new GradeMergeRequest(from, into));
    }
}
