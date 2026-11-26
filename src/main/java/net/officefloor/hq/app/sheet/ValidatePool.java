package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Validates a pool name: trimmed, not blank, at most 200 characters. */
public class ValidatePool {
    public void validate(@RequestBody PoolRequest request, Out<ValidPool> pool) throws InvalidPoolException {
        String name = request == null || request.name() == null ? "" : request.name().trim();
        if (name.isEmpty()) {
            throw new InvalidPoolException("Enter a pool name");
        }
        if (name.length() > 200) {
            throw new InvalidPoolException("A pool name is at most 200 characters");
        }
        pool.set(new ValidPool(name));
    }
}
