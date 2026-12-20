package com.prepguard.interview.agent;

public final class PromptSafety {
    private PromptSafety() {}

    public static String xmlText(String value) {
        return value.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;");
    }
}
