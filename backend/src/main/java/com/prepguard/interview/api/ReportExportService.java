package com.prepguard.interview.api;

import com.prepguard.interview.domain.EvaluationReport;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.springframework.stereotype.Service;

@Service
public class ReportExportService {
    public String markdown(EvaluationReport report) {
        var text = new StringBuilder("# Round Forge AI Interview Report\n\n");
        text.append("**Overall score:** ").append(report.overallScore()).append("/100  \n")
            .append("**Hire signal:** ").append(report.hireSignal()).append("\n\n")
            .append("## Dimension scores\n\n")
            .append("| Dimension | Score |\n|---|---:|\n")
            .append("| Technical depth | ").append(report.dimensionScores().technicalDepth()).append(" |\n")
            .append("| Problem solving | ").append(report.dimensionScores().problemSolving()).append(" |\n")
            .append("| Communication clarity | ").append(report.dimensionScores().communicationClarity()).append(" |\n")
            .append("| JD alignment | ").append(report.dimensionScores().jdAlignment()).append(" |\n\n")
            .append("## Question feedback\n");
        for (var item : report.questionFeedback()) {
            text.append("\n### ").append(item.topic()).append("\n\n")
                .append("**Your answer:** ").append(item.candidateAnswer()).append("\n\n")
                .append("**Strengths:** ").append(String.join("; ", item.strengths())).append("\n\n")
                .append("**Missing points:** ").append(String.join("; ", item.missingPoints())).append("\n\n")
                .append("**Ideal answer:** ").append(item.idealAnswer()).append("\n");
        }
        text.append("\n## Study checklist\n");
        for (var item : report.studyChecklist()) {
            text.append("- [").append(item.completed() ? "x" : " ").append("] ")
                .append(item.topic()).append(": ").append(item.action()).append("\n");
        }
        text.append("\n## Recurring gaps\n");
        report.recurringGaps().forEach(gap -> text.append("- ").append(gap).append("\n"));
        return text.toString();
    }

    public byte[] pdf(EvaluationReport report) {
        try (var document = new PDDocument(); var output = new ByteArrayOutputStream()) {
            List<String> lines = wrap(markdown(report), 88);
            PDPage page = new PDPage(PDRectangle.LETTER);
            document.addPage(page);
            float y = page.getMediaBox().getHeight() - 48;
            PDPageContentStream stream = new PDPageContentStream(document, page);
            stream.beginText();
            stream.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 9);
            stream.setLeading(12);
            stream.newLineAtOffset(42, y);
            for (String line : lines) {
                if (y < 48) {
                    stream.endText();
                    stream.close();
                    page = new PDPage(PDRectangle.LETTER);
                    document.addPage(page);
                    y = page.getMediaBox().getHeight() - 48;
                    stream = new PDPageContentStream(document, page);
                    stream.beginText();
                    stream.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 9);
                    stream.setLeading(12);
                    stream.newLineAtOffset(42, y);
                }
                stream.showText(toAscii(line));
                stream.newLine();
                y -= 12;
            }
            stream.endText();
            stream.close();
            document.save(output);
            return output.toByteArray();
        } catch (IOException exception) {
            throw new IllegalStateException("Unable to generate the PDF report", exception);
        }
    }

    private List<String> wrap(String text, int width) {
        var result = new ArrayList<String>();
        for (String line : text.split("\\R")) {
            while (line.length() > width) {
                int split = line.lastIndexOf(' ', width);
                if (split < 1) {
                    split = width;
                }
                result.add(line.substring(0, split));
                line = line.substring(split).stripLeading();
            }
            result.add(line);
        }
        return result;
    }

    private String toAscii(String value) {
        return Normalizer.normalize(value, Normalizer.Form.NFKD)
            .replaceAll("\\p{M}", "")
            .replaceAll("[^\\x20-\\x7E]", "?");
    }
}
