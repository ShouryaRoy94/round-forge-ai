package com.prepguard.mcp;

import com.prepguard.config.CurrentUser;
import com.prepguard.interview.agent.IntakeAgentService;
import com.prepguard.interview.application.InterviewApplicationService;
import com.prepguard.interview.application.RequestRateLimiter;
import com.prepguard.mcp.McpToolContracts.CodeSnippetEvaluation;
import com.prepguard.mcp.McpToolContracts.CodeSnippetInput;
import com.prepguard.mcp.McpToolContracts.DomainRubric;
import com.prepguard.mcp.McpToolContracts.DomainRubricInput;
import com.prepguard.mcp.McpToolContracts.ResumeParseInput;
import com.prepguard.mcp.McpToolContracts.ResumeParseOutput;
import com.prepguard.mcp.McpToolContracts.SessionStateOutput;
import com.prepguard.mcp.McpToolContracts.SessionStateUpdateInput;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

@Component
public class PrepGuardMcpTools {
    private static final Pattern LOOP = Pattern.compile("\\b(for|while|foreach)\\b");
    private static final Pattern RECURSION = Pattern.compile("\\b(recursive|recursion)\\b", Pattern.CASE_INSENSITIVE);
    private final ObjectProvider<IntakeAgentService> intakeAgents;
    private final ObjectProvider<InterviewApplicationService> interviews;
    private final CurrentUser currentUser;
    private final RequestRateLimiter rateLimiter;

    public PrepGuardMcpTools(
        ObjectProvider<IntakeAgentService> intakeAgents,
        ObjectProvider<InterviewApplicationService> interviews,
        CurrentUser currentUser,
        RequestRateLimiter rateLimiter
    ) {
        this.intakeAgents = intakeAgents;
        this.interviews = interviews;
        this.currentUser = currentUser;
        this.rateLimiter = rateLimiter;
    }

    @Tool(name = "parse_resume_context", description = "Extract typed candidate skills, projects, gaps, and resume probes from untrusted resume and job-description text.")
    public ResumeParseOutput parseResumeContext(ResumeParseInput input) {
        rateLimiter.check(authenticatedUser(), "create", 5, 60);
        if (input == null || input.resumeText() == null || input.resumeText().isBlank()
            || input.resumeText().length() > 50000
            || input.jobDescription() == null || input.jobDescription().isBlank()
            || input.jobDescription().length() > 30000) {
            throw new IllegalArgumentException("Resume or job description is empty or exceeds its size limit");
        }
        return new ResumeParseOutput(intakeAgents.getObject().parse(
            null, input.resumeText(), input.jobDescription()
        ));
    }

    @Tool(name = "fetch_domain_rubric", description = "Return observable answer grading signals for a common interview domain.")
    public DomainRubric fetchDomainRubric(DomainRubricInput input) {
        String domain = input == null ? null : input.domain();
        if (domain == null || domain.isBlank() || domain.length() > 100) {
            throw new IllegalArgumentException("Domain must contain between 1 and 100 characters");
        }
        String normalized = domain.toLowerCase(Locale.ROOT);
        if (normalized.contains("system") || normalized.contains("design")) {
            return new DomainRubric("system_design",
                List.of("Clarifies requirements and constraints", "Compares scalable components and failure modes"),
                List.of("Presents a plausible architecture with basic trade-offs"),
                List.of("Lists technologies without explaining data flow, scale, or reliability"));
        }
        if (normalized.contains("behavior") || normalized.contains("leadership")) {
            return new DomainRubric("behavioral",
                List.of("Specific situation, personal actions, measurable outcome, and learning"),
                List.of("Relevant example with understandable contribution and outcome"),
                List.of("Vague team-level claims without specific actions or results"));
        }
        return new DomainRubric("technical",
            List.of("Correct reasoning, edge cases, complexity, and trade-offs"),
            List.of("Mostly correct solution with a reasonable explanation"),
            List.of("Unsupported claims, missing edge cases, or no coherent approach"));
    }

    @Tool(name = "evaluate_code_snippet", description = "Perform bounded heuristic complexity and edge-case checks. The code is inspected as text and is never executed.")
    public CodeSnippetEvaluation evaluateCodeSnippet(CodeSnippetInput input) {
        if (input == null || input.code() == null || input.code().isBlank()
            || input.code().length() > 20000 || input.language() == null
            || input.language().isBlank() || input.language().length() > 40) {
            throw new IllegalArgumentException("Code or language is empty or exceeds its size limit");
        }
        String code = input.code();
        long loopCount = LOOP.matcher(code).results().count();
        var complexity = new java.util.ArrayList<String>();
        if (loopCount == 0 && !RECURSION.matcher(code).find()) {
            complexity.add("No obvious loop or recursion detected; inspect called methods before assigning complexity.");
        } else if (loopCount > 1) {
            complexity.add("Multiple loop constructs detected; nested-loop complexity may be quadratic or higher.");
        } else {
            complexity.add("Loop or recursion detected; analyze input-dependent iteration and termination.");
        }
        var edgeCases = new java.util.ArrayList<String>();
        edgeCases.add("Check empty and single-element inputs.");
        edgeCases.add("Check null or missing values where the language permits them.");
        edgeCases.add("Check numeric boundaries, overflow, and invalid input.");
        if (code.contains("/") || code.contains("%")) {
            edgeCases.add("Check division by zero and negative-number behavior.");
        }
        if (code.contains("[") || code.contains("index")) {
            edgeCases.add("Check index bounds and off-by-one conditions.");
        }
        return new CodeSnippetEvaluation(List.copyOf(complexity), List.copyOf(edgeCases),
            "Heuristic text inspection only; no code was executed.");
    }

    @Tool(name = "update_session_state", description = "Apply a bounded hint, follow-up, or topic-advance action to the authenticated user's active interview.")
    public SessionStateOutput updateSessionState(SessionStateUpdateInput input) {
        if (input == null || input.sessionId() == null || input.action() == null) {
            throw new IllegalArgumentException("A session ID and state action are required");
        }
        var userId = authenticatedUser();
        if (input.action() == McpToolContracts.SessionAction.HINT) {
            rateLimiter.check(userId, "hint", 10, 60);
        } else {
            rateLimiter.check(userId, "message", 30, 60);
        }
        var updated = interviews.getObject().updateStateFromMcp(
            userId, input.sessionId(), input.action().name()
        );
        return new SessionStateOutput(updated);
    }

    private java.util.UUID authenticatedUser() {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof Jwt jwt)) {
            throw new IllegalStateException("An authenticated JWT is required for this tool");
        }
        return currentUser.id(jwt);
    }
}
