package net.officefloor.hq.app.period;

import jakarta.validation.Valid;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Reads who undoes the last rollover. */
public class ValidateRolloverUndo {
    public void validate(@RequestBody @Valid RolloverUndoRequest request, Out<RolloverUndoRequest> body) {
        body.set(new RolloverUndoRequest(request.user().trim()));
    }
}
