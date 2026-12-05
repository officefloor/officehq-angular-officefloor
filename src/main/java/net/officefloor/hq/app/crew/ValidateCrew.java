package net.officefloor.hq.app.crew;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Reads the crew: its name, trimmed (refused when blank), and its lead (refused when none is chosen). */
public class ValidateCrew {
    public void validate(@RequestBody(required = false) CrewRequest request, Out<ValidCrew> body)
            throws InvalidCrewException {
        String t = request == null || request.name() == null ? "" : request.name().trim();
        if (t.isEmpty()) throw new InvalidCrewException("A crew name cannot be blank.");
        if (t.length() > 200) throw new InvalidCrewException("A crew name is at most 200 characters.");
        long lead;
        try {
            lead = Long.parseLong(request.leadId() == null ? "" : request.leadId().trim());
        } catch (NumberFormatException e) {
            throw new InvalidCrewException("Choose a lead for the crew.");
        }
        body.set(new ValidCrew(t, lead));
    }
}
