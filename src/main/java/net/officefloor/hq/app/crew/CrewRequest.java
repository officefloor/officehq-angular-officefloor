package net.officefloor.hq.app.crew;

/** Request body to add a crew: who is acting, the crew's name and the lead's person id. */
public record CrewRequest(String user, String name, String leadId) {
}
