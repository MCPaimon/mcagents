package io.github.mcpaimon.mcagents.common.account;

import java.util.regex.Pattern;

/** What an API key looks like. */
public final class ApiKeys {

    private static final Pattern USABLE = Pattern.compile("[\\x21-\\x7E]+");
    private static final Pattern IN_TEXT = Pattern.compile("(?:sk-|gsk_|xai-|AIza)[A-Za-z0-9_-]{16,}");

    private ApiKeys() {
    }

    /**
     * Tells whether a key can be sent. One pasted with an invisible character cannot, and Java would
     * print it in the error.
     *
     * @param key The key.
     * @return True for visible ASCII characters only.
     */
    public static boolean isUsable(String key) {
        return USABLE.matcher(key).matches();
    }

    /**
     * Hides the keys in a text that is shown or kept.
     *
     * @param text The text.
     * @return The text with only the first three and the last four characters of each key.
     */
    public static String mask(String text) {
        return IN_TEXT.matcher(text).replaceAll(found -> {
            String key = found.group();
            return key.substring(0, 3) + "..." + key.substring(key.length() - 4);
        });
    }
}
