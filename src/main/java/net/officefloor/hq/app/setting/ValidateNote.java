package net.officefloor.hq.app.setting;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind the note and refuse a blank one before anything is loaded or written. */
public class ValidateNote {

    public void validate(@RequestBody NoteRequest request, Out<NoteText> body) throws InvalidSettingException {
        String text = request == null || request.text() == null ? "" : request.text().trim();
        if (text.isEmpty()) {
            throw new InvalidSettingException("Give the note's text.");
        }
        if (text.length() > 1000) {
            throw new InvalidSettingException("A note is at most 1000 characters.");
        }
        body.set(new NoteText(text));
    }
}
