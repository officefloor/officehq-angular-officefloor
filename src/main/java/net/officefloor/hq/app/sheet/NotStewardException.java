package net.officefloor.hq.app.sheet;

import net.officefloor.hq.app.setting.ViewerRefusedException;

/** A sheet action only a steward may take, asked by someone else: refused, nothing written. */
public class NotStewardException extends ViewerRefusedException {
    private static final long serialVersionUID = 1L;

    public NotStewardException(String message) {
        super(message);
    }
}
