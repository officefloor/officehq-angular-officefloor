package net.officefloor.hq.app.signin;

/** The body of a sign-in: just a name, there is no password. */
public record SignInRequest(String name) {
}
