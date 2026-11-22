package net.officefloor.hq.app.plan;

/**
 * A validated generate of the sheet's plans' claims. {@code refusal} is set when the user may not change the sheet
 * (a viewer, or an archived sheet): a generate with nothing to make still reports 0, one that would make a claim is refused.
 */
public record PlanGenerate(String sheetId, String user, String refusal) {
}
