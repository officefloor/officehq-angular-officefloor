package net.officefloor.hq.app.signin;

import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.RequestBody;

/** POST /api/signin: accept a typed name (no password) and return the signed-in name. */
public class SignIn {
    public void signIn(@RequestBody SignInRequest request, ObjectResponse<SignInRequest> response)
            throws InvalidSheetException {
        String name = request == null || request.name() == null ? "" : request.name().trim();
        if (name.isEmpty() || name.length() > 200) throw new InvalidSheetException("Enter your name.");
        response.send(new SignInRequest(name));
    }
}
