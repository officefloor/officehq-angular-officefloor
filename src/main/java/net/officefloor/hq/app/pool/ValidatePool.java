package net.officefloor.hq.app.pool;

import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Validate a pool before anything is written: name trimmed, not blank (a repeat is refused on save). */
public class ValidatePool {
    public void validate(@RequestBody PoolRequest request, Out<PoolRequest> pool)
            throws InvalidSheetRequestException {
        String t = request == null || request.name() == null ? "" : request.name().trim();
        if (t.isEmpty()) {
            throw new InvalidSheetRequestException("Enter a pool name.");
        }
        if (t.length() > 200) {
            throw new InvalidSheetRequestException("A pool name is at most 200 characters.");
        }
        pool.set(new PoolRequest(t));
    }
}
