package net.officefloor.hq.app.person;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind the move and check its direction is up or down before anything is loaded. */
public class ValidateMove {

    public void validate(@RequestBody MoveRequest request, Out<MoveInput> inputOut) throws InvalidPersonException {
        String direction = request == null || request.direction() == null ? "" : request.direction().trim();
        switch (direction) {
            case "up" -> inputOut.set(new MoveInput(true));
            case "down" -> inputOut.set(new MoveInput(false));
            default -> throw new InvalidPersonException("A person moves up or down.");
        }
    }
}
