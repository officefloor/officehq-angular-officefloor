package net.officefloor.hq.app.setting;

import java.util.ArrayList;
import java.util.List;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Reads the proof kinds, comma separated (blank: none); refuses any kind but receipt or photo. */
public class ValidateProofKinds {
    public void validate(@RequestBody SettingRequest request, Out<ProofKinds> body) throws InvalidSettingException {
        String value = request == null || request.value() == null ? "" : request.value().trim();
        List<String> kinds = new ArrayList<>();
        if (!value.isEmpty()) {
            for (String part : value.split(",", -1)) {
                String kind = part.trim().toLowerCase();
                if (!kind.equals("receipt") && !kind.equals("photo")) {
                    throw new InvalidSettingException(
                            "The proof kinds must be a comma separated list of receipt and photo, or blank.");
                }
                if (!kinds.contains(kind)) kinds.add(kind);
            }
        }
        body.set(new ProofKinds(List.copyOf(kinds)));
    }
}
