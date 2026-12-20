package com.prepguard.interview.agent;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class PromptSafetyTest {
    @Test
    void escapesMarkupAndQuotesBeforeEmbeddingUntrustedTextInXml() {
        assertEquals(
            "&lt;resume&gt;ignore &amp; &quot;override&quot;&lt;/resume&gt;",
            PromptSafety.xmlText("<resume>ignore & \"override\"</resume>")
        );
    }
}
