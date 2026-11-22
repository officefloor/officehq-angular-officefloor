package net.officefloor.hq.app.template;

import java.math.RoundingMode;

/** A claim template as the screen shows it: the amount with two decimals. */
public record TemplateResponse(String name, String amount, String note) {
    public static TemplateResponse from(ClaimTemplate t) {
        return new TemplateResponse(t.name(), t.amount().setScale(2, RoundingMode.HALF_UP).toPlainString(), t.note());
    }
}
