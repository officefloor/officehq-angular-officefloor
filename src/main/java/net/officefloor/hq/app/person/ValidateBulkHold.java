package net.officefloor.hq.app.person;

import java.util.LinkedHashSet;
import java.util.Set;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind the selected people and the hold's dates; refuse an empty selection, or dates that are not real
 *  dates or out of order (exactly as the row's hold does), before anything is loaded. */
public class ValidateBulkHold {

    public void validate(@RequestBody BulkHoldRequest request, Out<BulkHoldInput> inputOut)
            throws InvalidPersonException {
        Set<Long> ids = new LinkedHashSet<>();
        if (request != null && request.personIds() != null) {
            for (Long id : request.personIds()) {
                if (id != null) {
                    ids.add(id);
                }
            }
        }
        if (ids.isEmpty()) {
            throw new InvalidPersonException("Select the people to hold.");
        }
        HoldInput hold = ValidateHold.check(request.from(), request.to());
        inputOut.set(new BulkHoldInput(ids.stream().toList(), hold));
    }
}
