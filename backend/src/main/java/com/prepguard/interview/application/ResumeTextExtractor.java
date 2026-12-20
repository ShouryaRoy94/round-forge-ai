package com.prepguard.interview.application;

import java.io.IOException;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Component;

@Component
public class ResumeTextExtractor {
    public String extract(byte[] pdfBytes) {
        try (var document = Loader.loadPDF(pdfBytes)) {
            String text = new PDFTextStripper().getText(document).strip();
            if (text.isBlank()) {
                throw new IllegalArgumentException("The PDF contains no extractable text");
            }
            return text;
        } catch (IOException exception) {
            throw new IllegalArgumentException("Unable to read the uploaded PDF", exception);
        }
    }
}
