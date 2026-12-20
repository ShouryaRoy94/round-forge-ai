package com.prepguard.interview.api;

import com.prepguard.config.CurrentUser;
import com.prepguard.interview.application.InterviewApplicationService;
import com.prepguard.interview.application.RequestRateLimiter;
import com.prepguard.interview.application.ResumeTextExtractor;
import com.prepguard.interview.domain.InterviewDtos;
import com.prepguard.interview.domain.InterviewTypes;
import com.prepguard.mcp.McpToolContracts;
import com.prepguard.mcp.PrepGuardMcpTools;
import jakarta.validation.Valid;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import reactor.core.publisher.Flux;

@Validated
@RestController
@RequestMapping("/api/interviews")
public class InterviewController {
    private final InterviewApplicationService interviews;
    private final CurrentUser currentUser;
    private final ResumeTextExtractor resumeTextExtractor;
    private final RequestRateLimiter rateLimiter;
    private final ReportExportService reportExportService;
    private final PrepGuardMcpTools mcpTools;

    public InterviewController(
        InterviewApplicationService interviews,
        CurrentUser currentUser,
        ResumeTextExtractor resumeTextExtractor,
        RequestRateLimiter rateLimiter,
        ReportExportService reportExportService,
        PrepGuardMcpTools mcpTools
    ) {
        this.interviews = interviews;
        this.currentUser = currentUser;
        this.resumeTextExtractor = resumeTextExtractor;
        this.rateLimiter = rateLimiter;
        this.reportExportService = reportExportService;
        this.mcpTools = mcpTools;
    }

    @PostMapping("/intake")
    public InterviewDtos.SessionResponse intake(
        @AuthenticationPrincipal Jwt jwt,
        @Valid @RequestBody InterviewDtos.IntakeRequest request
    ) {
        UUID userId = currentUser.id(jwt);
        rateLimiter.check(userId, "create", 5, 60);
        return interviews.create(userId, request, request.resumeText());
    }

    @PostMapping(value = "/intake/pdf", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public InterviewDtos.SessionResponse intakePdf(
        @AuthenticationPrincipal Jwt jwt,
        @Valid @RequestPart("request") InterviewDtos.IntakeRequest request,
        @RequestPart("resumeFile") MultipartFile resumeFile
    ) throws java.io.IOException {
        if (resumeFile.isEmpty() || resumeFile.getSize() > 8 * 1024 * 1024) {
            throw new IllegalArgumentException("Resume PDF must be between 1 byte and 8 MB");
        }
        UUID userId = currentUser.id(jwt);
        rateLimiter.check(userId, "create", 5, 60);
        String text = resumeTextExtractor.extract(resumeFile.getBytes());
        return interviews.create(userId, request, text);
    }

    @GetMapping
    public java.util.List<InterviewDtos.SessionResponse> list(@AuthenticationPrincipal Jwt jwt) {
        return interviews.list(currentUser.id(jwt));
    }

    @GetMapping("/{id}")
    public InterviewDtos.SessionResponse get(
        @AuthenticationPrincipal Jwt jwt, @PathVariable UUID id
    ) {
        return interviews.get(currentUser.id(jwt), id);
    }

    @PutMapping("/{id}/context")
    public InterviewDtos.SessionResponse updateContext(
        @AuthenticationPrincipal Jwt jwt,
        @PathVariable UUID id,
        @Valid @RequestBody InterviewDtos.ContextUpdateRequest request
    ) {
        return interviews.updateContext(currentUser.id(jwt), id, request.context());
    }

    @PostMapping("/{id}/blueprint")
    public InterviewDtos.SessionResponse blueprint(
        @AuthenticationPrincipal Jwt jwt,
        @PathVariable UUID id,
        @Valid @RequestBody InterviewDtos.BlueprintRequest request
    ) {
        return interviews.createBlueprint(currentUser.id(jwt), id, request.questionBudget());
    }

    @PostMapping("/{id}/start")
    public InterviewDtos.TurnResponse start(
        @AuthenticationPrincipal Jwt jwt, @PathVariable UUID id
    ) {
        return interviews.start(currentUser.id(jwt), id);
    }

    @GetMapping("/{id}/turns")
    public java.util.List<InterviewDtos.TurnResponse> turns(
        @AuthenticationPrincipal Jwt jwt,
        @PathVariable UUID id,
        @RequestParam(defaultValue = "-1") int afterTurnIndex
    ) {
        return interviews.history(currentUser.id(jwt), id, afterTurnIndex);
    }

    @PostMapping(value = "/{id}/turns/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<ServerSentEvent<InterviewDtos.StreamEvent>> answer(
        @AuthenticationPrincipal Jwt jwt,
        @PathVariable UUID id,
        @Valid @RequestBody InterviewDtos.AnswerRequest request
    ) {
        UUID userId = currentUser.id(jwt);
        rateLimiter.check(userId, "message", 30, 60);
        return interviews.answerStream(userId, id, request)
            .map(token -> ServerSentEvent.builder(
                new InterviewDtos.StreamEvent("token", token, null)
            ).event("token").build())
            .concatWithValues(ServerSentEvent.builder(
                new InterviewDtos.StreamEvent("done", "", null)
            ).event("done").build())
            .onErrorResume(exception -> Flux.just(ServerSentEvent.builder(
                new InterviewDtos.StreamEvent(
                    "error", "The response could not be completed. Your answer is saved.", null
                )
            ).event("error").build()));
    }

    @PostMapping("/{id}/hint")
    public InterviewDtos.TurnResponse hint(
        @AuthenticationPrincipal Jwt jwt, @PathVariable UUID id
    ) {
        UUID userId = currentUser.id(jwt);
        rateLimiter.check(userId, "hint", 10, 60);
        return interviews.hint(userId, id);
    }

    @PostMapping("/{id}/skip")
    public InterviewDtos.SkipResponse skip(
        @AuthenticationPrincipal Jwt jwt, @PathVariable UUID id
    ) {
        return interviews.skip(currentUser.id(jwt), id);
    }

    @PostMapping("/{id}/pause")
    public InterviewDtos.SessionResponse pause(
        @AuthenticationPrincipal Jwt jwt, @PathVariable UUID id
    ) {
        return interviews.pause(currentUser.id(jwt), id);
    }

    @PostMapping("/{id}/resume")
    public InterviewDtos.SessionResponse resume(
        @AuthenticationPrincipal Jwt jwt, @PathVariable UUID id
    ) {
        return interviews.resume(currentUser.id(jwt), id);
    }

    @PostMapping("/{id}/end")
    public InterviewDtos.SessionResponse end(
        @AuthenticationPrincipal Jwt jwt, @PathVariable UUID id
    ) {
        return interviews.end(currentUser.id(jwt), id);
    }

    @PostMapping("/{id}/scratchpad/evaluate")
    public McpToolContracts.CodeSnippetEvaluation evaluateCode(
        @AuthenticationPrincipal Jwt jwt,
        @PathVariable UUID id,
        @Valid @RequestBody InterviewDtos.CodeSnippetRequest request
    ) {
        interviews.get(currentUser.id(jwt), id);
        return mcpTools.evaluateCodeSnippet(new McpToolContracts.CodeSnippetInput(
            request.code(), request.language()
        ));
    }

    @GetMapping("/{id}/report")
    public ResponseEntity<InterviewDtos.ReportStatusResponse> report(
        @AuthenticationPrincipal Jwt jwt, @PathVariable UUID id
    ) {
        var session = interviews.get(currentUser.id(jwt), id);
        var report = interviews.report(currentUser.id(jwt), id);
        var body = new InterviewDtos.ReportStatusResponse(session.status(), report);
        if (session.status() == InterviewTypes.Status.EVALUATING) {
            return ResponseEntity.accepted().body(body);
        }
        return ResponseEntity.ok(body);
    }

    @PatchMapping("/{id}/report/checklist/{itemId}")
    public com.prepguard.interview.domain.EvaluationReport checklist(
        @AuthenticationPrincipal Jwt jwt,
        @PathVariable UUID id,
        @PathVariable String itemId,
        @Valid @RequestBody InterviewDtos.ChecklistUpdateRequest request
    ) {
        return interviews.updateChecklist(
            currentUser.id(jwt), id, itemId, request.completed()
        );
    }

    @GetMapping("/{id}/report/export")
    public ResponseEntity<byte[]> export(
        @AuthenticationPrincipal Jwt jwt,
        @PathVariable UUID id,
        @RequestParam(defaultValue = "markdown") String format
    ) {
        var report = interviews.report(currentUser.id(jwt), id);
        if (report == null) {
            throw new IllegalStateException("Report is not ready yet");
        }
        byte[] content;
        MediaType mediaType;
        String extension;
        if ("pdf".equalsIgnoreCase(format)) {
            content = reportExportService.pdf(report);
            mediaType = MediaType.APPLICATION_PDF;
            extension = "pdf";
        } else if ("markdown".equalsIgnoreCase(format) || "md".equalsIgnoreCase(format)) {
            content = reportExportService.markdown(report).getBytes(StandardCharsets.UTF_8);
            mediaType = MediaType.parseMediaType("text/markdown");
            extension = "md";
        } else {
            throw new IllegalArgumentException("Supported export formats are pdf and markdown");
        }
        var disposition = ContentDisposition.attachment()
            .filename("round-forge-report-" + id + "." + extension)
            .build();
        return ResponseEntity.ok()
            .contentType(mediaType)
            .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
            .body(content);
    }
}
