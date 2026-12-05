package net.officefloor.hq.app.template;

import net.officefloor.hq.app.claim.Claim;

/** A claim template as the screen shows it: the amount as money with two decimals. */
public record TemplateResponse(String name, String amount, String note) {
    public static TemplateResponse from(Template t) {
        return new TemplateResponse(t.name(), Claim.money(t.amountCents()), t.note());
    }
}
