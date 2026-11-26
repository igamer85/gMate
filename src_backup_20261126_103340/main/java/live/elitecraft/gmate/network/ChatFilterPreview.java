package live.elitecraft.gmate.network;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class ChatFilterPreview {
    private static final List<Pattern> RULES = List.of(
        "bc", "mc", "bkl", "chutiya", "madarchod",
        "behenchod", "gandu", "fuck", "shit", "bitch"
    ).stream().map(w -> Pattern.compile("(?i)\\b" + w + "\\b")).toList();

    public static String sanitize(String input, boolean[] flagged) {
        String out = input;
        for (Pattern p : RULES) {
            Matcher m = p.matcher(out);
            if (m.find()) {
                flagged[0] = true;
                out = m.replaceAll("****");
            }
        }
        return out;
    }
}
