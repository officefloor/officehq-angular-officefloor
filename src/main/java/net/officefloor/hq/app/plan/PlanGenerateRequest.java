package net.officefloor.hq.app.plan;

/** Request body to generate the plans' claims: who is acting. */
public record PlanGenerateRequest(String user) {
}
