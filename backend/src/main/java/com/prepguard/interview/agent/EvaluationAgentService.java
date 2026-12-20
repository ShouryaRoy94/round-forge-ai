package com.prepguard.interview.agent;

import com.prepguard.interview.domain.EvaluationReport;
import com.prepguard.interview.persistence.InterviewSessionEntity;
import com.prepguard.interview.persistence.InterviewTurnEntity;
import com.prepguard.interview.persistence.LlmAuditLogEntity;
import com.prepguard.interview.persistence.LlmAuditLogRepository;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.stereotype.Service;

@Service
public class EvaluationAgentService {
    private final ChatClient chatClient;
    private final LlmAuditLogRepository auditLogs;
    private final String modelName;
    private final StructuredOutputValidator outputValidator;

    public EvaluationAgentService(
        ChatModel chatModel,
        LlmAuditLogRepository auditLogs,
        StructuredOutputValidator outputValidator,
        @Value("${spring.ai.google.genai.chat.options.model:gemini-3.5-flash-lite}") String modelName
    ) {
        this.chatClient = ChatClient.builder(chatModel).build();
        this.auditLogs = auditLogs;
        this.outputValidator = outputValidator;
        this.modelName = modelName;
    }

    public EvaluationReport evaluate(
        InterviewSessionEntity session,
        List<InterviewTurnEntity> turns
    ) {
        long start = System.nanoTime();
        String transcript = turns.stream()
            .map(turn -> "turn=" + turn.getTurnIndex()
                + ",role=" + turn.getRole()
                + ",topic=" + PromptSafety.xmlText(turn.getTopic() == null ? "" : turn.getTopic())
                + ",hint=" + turn.isHint()
                + ",skipped=" + turn.isSkipped()
                + ",content=<turn>" + PromptSafety.xmlText(turn.getContent()) + "</turn>"
                + (turn.getCodeSnippet() == null ? "" : ",code=<candidate_code>"
                    + PromptSafety.xmlText(turn.getCodeSnippet()) + "</candidate_code>"))
            .reduce((left, right) -> left + "\n" + right)
            .orElse("");
        try {
            EvaluationReport generated = chatClient.prompt()
                .system("""
                    Evaluate the candidate against the provided interview blueprint rubric and
                    transcript. Return only the EvaluationReport schema. Be evidence-based, account
                    for hints and skipped questions, and do not infer facts not present in the
                    transcript. Keep ideal answers specific and technically sound.
                    """)
                .user("""
                    blueprint=<blueprint>%s</blueprint>
                    candidateContext=<candidate_context>%s</candidate_context>
                    transcript=<transcript>%s</transcript>
                    """.formatted(
                    PromptSafety.xmlText(session.getBlueprint().toString()),
                    PromptSafety.xmlText(session.getCandidateContext().toString()),
                    transcript
                ))
                .call()
                .entity(EvaluationReport.class);
            outputValidator.requireValid(generated);
            auditLogs.save(LlmAuditLogEntity.completed(
                session.getId(), "EVALUATION", modelName,
                Duration.ofNanos(System.nanoTime() - start).toMillis()
            ));
            return new EvaluationReport(
                session.getId(), generated.overallScore(), generated.hireSignal(),
                generated.dimensionScores(), generated.questionFeedback(),
                generated.studyChecklist(), generated.recurringGaps()
            );
        } catch (RuntimeException exception) {
            auditLogs.save(LlmAuditLogEntity.failed(
                session.getId(), "EVALUATION", modelName,
                Duration.ofNanos(System.nanoTime() - start).toMillis(), exception.getMessage()
            ));
            throw exception;
        }
    }
}
