package com.prepguard.interview.application;

import com.prepguard.interview.agent.BlueprintAgentService;
import com.prepguard.interview.agent.IntakeAgentService;
import com.prepguard.interview.agent.InterviewerAgentService;
import com.prepguard.interview.domain.CandidateContext;
import com.prepguard.interview.domain.EvaluationReport;
import com.prepguard.interview.domain.InterviewBlueprint;
import com.prepguard.interview.domain.InterviewDecision;
import com.prepguard.interview.domain.InterviewDtos;
import com.prepguard.interview.domain.InterviewTypes;
import com.prepguard.interview.domain.SessionStateTracker;
import com.prepguard.interview.persistence.EvaluationReportEntity;
import com.prepguard.interview.persistence.EvaluationReportRepository;
import com.prepguard.interview.persistence.InterviewSessionEntity;
import com.prepguard.interview.persistence.InterviewSessionRepository;
import com.prepguard.interview.persistence.InterviewTurnEntity;
import com.prepguard.interview.persistence.InterviewTurnRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import reactor.core.publisher.Flux;

@Service
public class InterviewApplicationService {
    private static final int MAX_TURNS = 60;

    private final InterviewSessionRepository sessions;
    private final InterviewTurnRepository turns;
    private final EvaluationReportRepository reports;
    private final IntakeAgentService intakeAgent;
    private final BlueprintAgentService blueprintAgent;
    private final InterviewerAgentService interviewerAgent;
    private final InterviewEvaluator evaluator;

    public InterviewApplicationService(
        InterviewSessionRepository sessions,
        InterviewTurnRepository turns,
        EvaluationReportRepository reports,
        IntakeAgentService intakeAgent,
        BlueprintAgentService blueprintAgent,
        InterviewerAgentService interviewerAgent,
        InterviewEvaluator evaluator
    ) {
        this.sessions = sessions;
        this.turns = turns;
        this.reports = reports;
        this.intakeAgent = intakeAgent;
        this.blueprintAgent = blueprintAgent;
        this.interviewerAgent = interviewerAgent;
        this.evaluator = evaluator;
    }

    public InterviewDtos.SessionResponse create(
        UUID userId,
        InterviewDtos.IntakeRequest request,
        String resumeText
    ) {
        if (resumeText == null || resumeText.isBlank()) {
            throw new IllegalArgumentException("Resume text or a readable PDF resume is required");
        }
        if (resumeText.length() > 50000) {
            throw new IllegalArgumentException("Resume text exceeds the 50000 character limit");
        }
        if (request.jobDescription().length() > 30000) {
            throw new IllegalArgumentException("Job description exceeds the 30000 character limit");
        }
        var session = sessions.save(new InterviewSessionEntity(
            userId,
            "Mock interview - " + request.mode().name().replace('_', ' ').toLowerCase(),
            request.mode(),
            request.difficulty(),
            request.persona(),
            request.durationMinutes(),
            resumeText,
            request.jobDescription()
        ));
        try {
            session.setParsedContext(intakeAgent.parse(
                session.getId(), resumeText, request.jobDescription()
            ));
            session = sessions.save(session);
            return toResponse(session);
        } catch (RuntimeException exception) {
            session.setStatus(InterviewTypes.Status.FAILED);
            sessions.save(session);
            throw exception;
        }
    }

    @Transactional(readOnly = true)
    public InterviewDtos.SessionResponse get(UUID userId, UUID sessionId) {
        return toResponse(ownedSession(userId, sessionId));
    }

    @Transactional(readOnly = true)
    public List<InterviewDtos.SessionResponse> list(UUID userId) {
        return sessions.findByUserIdOrderByCreatedAtDesc(userId).stream()
            .map(this::toResponse)
            .toList();
    }

    @Transactional
    public InterviewDtos.SessionResponse updateContext(
        UUID userId, UUID sessionId, CandidateContext context
    ) {
        var session = ownedSession(userId, sessionId);
        requireStatus(session, InterviewTypes.Status.INTAKE_PARSED);
        session.setContext(context);
        return toResponse(session);
    }

    public InterviewDtos.SessionResponse createBlueprint(UUID userId, UUID sessionId, int questionBudget) {
        var session = ownedSession(userId, sessionId);
        requireStatus(session, InterviewTypes.Status.INTAKE_PARSED);
        var blueprint = blueprintAgent.generate(
            sessionId, session.getCandidateContext(), session.getMode(), session.getDifficulty(),
            session.getPersona(), session.getDurationMinutes(), questionBudget
        );
        session.setBlueprint(blueprint);
        return toResponse(sessions.save(session));
    }

    public InterviewDtos.TurnResponse start(UUID userId, UUID sessionId) {
        var session = ownedSession(userId, sessionId);
        requireStatus(session, InterviewTypes.Status.BLUEPRINT_READY);
        session.start();
        String openingQuestion = interviewerAgent.openingQuestion(session);
        var turn = new InterviewTurnEntity(
            sessionId, (int) turns.countBySessionId(sessionId),
            InterviewTypes.TurnRole.INTERVIEWER, interviewerAgent.currentTopic(session).topic(),
            openingQuestion, null, false, false, false, null
        );
        session.setState(copyState(session.getState(), 1, null, null, null, null, null));
        sessions.save(session);
        turns.save(turn);
        return toTurn(turn);
    }

    public List<InterviewDtos.TurnResponse> history(UUID userId, UUID sessionId, int afterTurnIndex) {
        ownedSession(userId, sessionId);
        return turns.findBySessionIdOrderByTurnIndexAsc(sessionId).stream()
            .filter(turn -> turn.getTurnIndex() > afterTurnIndex)
            .map(this::toTurn)
            .toList();
    }

    public Flux<String> answerStream(
        UUID userId, UUID sessionId, InterviewDtos.AnswerRequest request
    ) {
        var session = ownedSession(userId, sessionId);
        requireStatus(session, InterviewTypes.Status.IN_PROGRESS);
        ensureTurnAvailable(session);
        if (request.codeOrNotes() != null && request.codeOrNotes().length() > 20000) {
            throw new IllegalArgumentException("Code or notes exceed the 20000 character limit");
        }

        var state = session.getState();
        var currentTopic = interviewerAgent.currentTopic(session);
        var history = turns.findBySessionIdOrderByTurnIndexAsc(sessionId);
        turns.save(new InterviewTurnEntity(
            sessionId, (int) turns.countBySessionId(sessionId), InterviewTypes.TurnRole.CANDIDATE,
            currentTopic.topic(), request.answer(), request.codeOrNotes(), false, false, false, null
        ));

        InterviewDecision decision = interviewerAgent.decide(
            session, request.answer(), request.codeOrNotes(), history
        );
        int questionsInTopic = state.questionsAskedInTopic();
        int nextTopicIndex = state.currentTopicIndex();
        int followUpCount = state.followUpCount();
        boolean advanceTopic = decision.advanceTopic();

        if (decision.followUp()) {
            followUpCount++;
        } else {
            questionsInTopic++;
            if (questionsInTopic >= currentTopic.questionCount()) {
                advanceTopic = true;
            }
        }
        if (advanceTopic) {
            nextTopicIndex++;
            questionsInTopic = 0;
            followUpCount = 0;
        }
        decision = new InterviewDecision(
            decision.response(), decision.followUp() && !advanceTopic,
            advanceTopic, decision.nextDifficulty()
        );
        session.setState(new SessionStateTracker(
            nextTopicIndex, questionsInTopic, followUpCount, state.maxFollowUpsPerTopic(),
            state.hintsUsed(), decision.nextDifficulty(), state.turnCount() + 1,
            elapsedSeconds(state), state.paused(), state.pausedAt(), state.activeSince()
        ));
        sessions.save(session);

        String assistantTopic = nextTopicIndex < session.getBlueprint().orderedTopics().size()
            ? session.getBlueprint().orderedTopics().get(nextTopicIndex).topic()
            : currentTopic.topic();
        StringBuilder fullResponse = new StringBuilder();
        InterviewDecision finalDecision = decision;
        AtomicBoolean responsePersisted = new AtomicBoolean();
        Runnable persistFallback = () -> {
            if (responsePersisted.compareAndSet(false, true)) {
                persistInterviewerReply(
                    userId, sessionId, assistantTopic, finalDecision.response(),
                    finalDecision.followUp()
                );
            }
        };
        return interviewerAgent.streamResponse(session, currentTopic, finalDecision, request.answer())
            .doOnNext(fullResponse::append)
            .onErrorResume(exception -> {
                persistFallback.run();
                return Flux.error(exception);
            })
            .doOnComplete(() -> {
                if (responsePersisted.compareAndSet(false, true)) {
                    persistInterviewerReply(
                        userId, sessionId, assistantTopic, fullResponse.toString(),
                        finalDecision.followUp()
                    );
                }
            })
            .doFinally(signal -> {
                if (signal == reactor.core.publisher.SignalType.CANCEL) {
                    persistFallback.run();
                }
            });
    }

    public InterviewDtos.TurnResponse hint(UUID userId, UUID sessionId) {
        var session = ownedSession(userId, sessionId);
        requireStatus(session, InterviewTypes.Status.IN_PROGRESS);
        ensureTurnAvailable(session);
        String text = interviewerAgent.hint(session);
        var state = session.getState();
        session.setState(new SessionStateTracker(
            state.currentTopicIndex(), state.questionsAskedInTopic(), state.followUpCount(),
            state.maxFollowUpsPerTopic(), state.hintsUsed() + 1, state.difficultyLevel(),
            state.turnCount() + 1, elapsedSeconds(state), state.paused(), state.pausedAt(),
            state.activeSince()
        ));
        sessions.save(session);
        var turn = turns.save(new InterviewTurnEntity(
            sessionId, (int) turns.countBySessionId(sessionId), InterviewTypes.TurnRole.INTERVIEWER,
            interviewerAgent.currentTopic(session).topic(), text, null, false, true, false, null
        ));
        return toTurn(turn);
    }

    public InterviewDtos.SkipResponse skip(UUID userId, UUID sessionId) {
        var session = ownedSession(userId, sessionId);
        requireStatus(session, InterviewTypes.Status.IN_PROGRESS);
        ensureTurnAvailable(session);
        var state = session.getState();
        var topic = interviewerAgent.currentTopic(session);
        int asked = state.questionsAskedInTopic() + 1;
        int topicIndex = state.currentTopicIndex();
        if (asked >= topic.questionCount()) {
            topicIndex++;
            asked = 0;
        }
        session.setState(new SessionStateTracker(
            topicIndex, asked, 0, state.maxFollowUpsPerTopic(), state.hintsUsed(),
            state.difficultyLevel(), state.turnCount() + 1, elapsedSeconds(state),
            state.paused(), state.pausedAt(), state.activeSince()
        ));
        if (topicIndex >= session.getBlueprint().orderedTopics().size()) {
            session.finish();
        }
        sessions.save(session);
        var skipped = turns.save(new InterviewTurnEntity(
            sessionId, (int) turns.countBySessionId(sessionId), InterviewTypes.TurnRole.CANDIDATE,
            topic.topic(), "Skipped question", null, false, false, true, null
        ));
        InterviewDtos.TurnResponse nextTurn = null;
        if (session.getStatus() == InterviewTypes.Status.IN_PROGRESS) {
            var nextTopic = interviewerAgent.currentTopic(session);
            String nextQuestion = interviewerAgent.openingQuestion(session);
            var interviewerTurn = turns.save(new InterviewTurnEntity(
                sessionId, (int) turns.countBySessionId(sessionId),
                InterviewTypes.TurnRole.INTERVIEWER, nextTopic.topic(),
                nextQuestion, null, false, false, false, null
            ));
            session.setState(copyState(
                session.getState(), 1, null, null, null, null, null
            ));
            sessions.save(session);
            nextTurn = toTurn(interviewerTurn);
        }
        if (session.getStatus() == InterviewTypes.Status.EVALUATING) {
            evaluator.evaluate(sessionId, userId);
        }
        return new InterviewDtos.SkipResponse(toTurn(skipped), nextTurn);
    }

    @Transactional
    public InterviewDtos.SessionResponse pause(UUID userId, UUID sessionId) {
        var session = ownedSession(userId, sessionId);
        requireStatus(session, InterviewTypes.Status.IN_PROGRESS);
        var state = session.getState();
        if (!state.paused()) {
            long elapsed = elapsedSeconds(state);
            session.setState(new SessionStateTracker(
                state.currentTopicIndex(), state.questionsAskedInTopic(), state.followUpCount(),
                state.maxFollowUpsPerTopic(), state.hintsUsed(), state.difficultyLevel(),
                state.turnCount(), elapsed, true, Instant.now(), null
            ));
        }
        return toResponse(session);
    }

    @Transactional
    public InterviewDtos.SessionResponse resume(UUID userId, UUID sessionId) {
        var session = ownedSession(userId, sessionId);
        requireStatus(session, InterviewTypes.Status.IN_PROGRESS);
        var state = session.getState();
        if (state.paused()) {
            session.setState(new SessionStateTracker(
                state.currentTopicIndex(), state.questionsAskedInTopic(), state.followUpCount(),
                state.maxFollowUpsPerTopic(), state.hintsUsed(), state.difficultyLevel(),
                state.turnCount(), state.elapsedSeconds(), false, null, Instant.now()
            ));
        }
        return toResponse(session);
    }

    public InterviewDtos.SessionResponse updateStateFromMcp(
        UUID userId, UUID sessionId, String action
    ) {
        var session = ownedSession(userId, sessionId);
        requireStatus(session, InterviewTypes.Status.IN_PROGRESS);
        ensureTurnAvailable(session);
        var state = session.getState();
        int topicIndex = state.currentTopicIndex();
        int questionsInTopic = state.questionsAskedInTopic();
        int followUpCount = state.followUpCount();
        int hintsUsed = state.hintsUsed();
        switch (action) {
            case "HINT" -> hintsUsed++;
            case "FOLLOW_UP" -> {
                if (followUpCount >= state.maxFollowUpsPerTopic()) {
                    throw new IllegalStateException("Topic follow-up limit reached");
                }
                followUpCount++;
            }
            case "ADVANCE" -> {
                if (topicIndex < session.getBlueprint().orderedTopics().size()) {
                    topicIndex++;
                }
                questionsInTopic = 0;
                followUpCount = 0;
            }
            default -> throw new IllegalArgumentException("Unsupported interview state action");
        }
        session.setState(new SessionStateTracker(
            topicIndex, questionsInTopic, followUpCount, state.maxFollowUpsPerTopic(),
            hintsUsed, state.difficultyLevel(), state.turnCount() + 1, elapsedSeconds(state),
            state.paused(), state.pausedAt(), state.activeSince()
        ));
        boolean evaluationNeeded = topicIndex >= session.getBlueprint().orderedTopics().size();
        if (evaluationNeeded) {
            session.finish();
        }
        var saved = sessions.save(session);
        if (evaluationNeeded) {
            evaluator.evaluate(sessionId, userId);
        }
        return toResponse(saved);
    }

    public InterviewDtos.SessionResponse end(UUID userId, UUID sessionId) {
        var session = ownedSession(userId, sessionId);
        if (session.getStatus() == InterviewTypes.Status.IN_PROGRESS) {
            session.finish();
            sessions.save(session);
            evaluator.evaluate(sessionId, userId);
        }
        return toResponse(session);
    }

    @Transactional(readOnly = true)
    public EvaluationReport report(UUID userId, UUID sessionId) {
        ownedSession(userId, sessionId);
        return reports.findBySessionId(sessionId)
            .map(EvaluationReportEntity::toReport)
            .orElse(null);
    }

    @Transactional
    public EvaluationReport updateChecklist(
        UUID userId, UUID sessionId, String itemId, boolean completed
    ) {
        ownedSession(userId, sessionId);
        var entity = reports.findBySessionId(sessionId)
            .orElseThrow(InterviewNotFoundException::new);
        var checklist = new ArrayList<EvaluationReport.StudyItem>();
        boolean found = false;
        for (var item : entity.toReport().studyChecklist()) {
            if (item.id().equals(itemId)) {
                checklist.add(new EvaluationReport.StudyItem(
                    item.id(), item.topic(), item.action(), completed
                ));
                found = true;
            } else {
                checklist.add(item);
            }
        }
        if (!found) {
            throw new InterviewNotFoundException();
        }
        entity.setStudyChecklist(checklist);
        return entity.toReport();
    }

    @Transactional(readOnly = true)
    public InterviewSessionEntity ownedSession(UUID userId, UUID sessionId) {
        return sessions.findByIdAndUserId(sessionId, userId)
            .orElseThrow(InterviewNotFoundException::new);
    }

    private long elapsedSeconds(SessionStateTracker state) {
        if (state.activeSince() == null) {
            return state.elapsedSeconds();
        }
        return state.elapsedSeconds() + Duration.between(state.activeSince(), Instant.now()).toSeconds();
    }

    private SessionStateTracker copyState(
        SessionStateTracker state,
        int turnIncrement,
        Integer topicIndex,
        Integer questionsInTopic,
        Integer followUpCount,
        Integer hintsUsed,
        InterviewTypes.Difficulty difficulty
    ) {
        return new SessionStateTracker(
            topicIndex == null ? state.currentTopicIndex() : topicIndex,
            questionsInTopic == null ? state.questionsAskedInTopic() : questionsInTopic,
            followUpCount == null ? state.followUpCount() : followUpCount,
            state.maxFollowUpsPerTopic(),
            hintsUsed == null ? state.hintsUsed() : hintsUsed,
            difficulty == null ? state.difficultyLevel() : difficulty,
            state.turnCount() + turnIncrement,
            elapsedSeconds(state),
            state.paused(),
            state.pausedAt(),
            state.activeSince()
        );
    }

    private void requireStatus(InterviewSessionEntity session, InterviewTypes.Status expected) {
        if (session.getStatus() != expected) {
            throw new IllegalStateException(
                "Interview must be in " + expected + " state; current state is " + session.getStatus()
            );
        }
    }

    private void ensureTurnAvailable(InterviewSessionEntity session) {
        if (session.getState().turnCount() >= MAX_TURNS) {
            throw new IllegalArgumentException("Interview turn limit reached");
        }
    }

    private void persistInterviewerReply(
        UUID userId,
        UUID sessionId,
        String topic,
        String content,
        boolean followUp
    ) {
        var latest = ownedSession(userId, sessionId);
        int turnIndex = (int) turns.countBySessionId(sessionId);
        turns.save(new InterviewTurnEntity(
            sessionId, turnIndex, InterviewTypes.TurnRole.INTERVIEWER, topic,
            content, null, followUp, false, false, null
        ));
        latest.setState(copyState(latest.getState(), 1, null, null, null, null, null));
        if (latest.getState().currentTopicIndex()
            >= latest.getBlueprint().orderedTopics().size()) {
            latest.finish();
        }
        sessions.save(latest);
        if (latest.getStatus() == InterviewTypes.Status.EVALUATING) {
            evaluator.evaluate(sessionId, userId);
        }
    }

    private InterviewDtos.SessionResponse toResponse(InterviewSessionEntity session) {
        var state = session.getState();
        var stateSnapshot = new SessionStateTracker(
            state.currentTopicIndex(), state.questionsAskedInTopic(), state.followUpCount(),
            state.maxFollowUpsPerTopic(), state.hintsUsed(), state.difficultyLevel(),
            state.turnCount(), elapsedSeconds(state), state.paused(), state.pausedAt(),
            state.activeSince()
        );
        return new InterviewDtos.SessionResponse(
            session.getId(), session.getTitle(), session.getStatus(), session.getMode(),
            session.getDifficulty(), session.getPersona(), session.getDurationMinutes(),
            session.getCandidateContext(), session.getBlueprint(), stateSnapshot,
            session.getCreatedAt().toEpochMilli()
        );
    }

    private InterviewDtos.TurnResponse toTurn(InterviewTurnEntity turn) {
        return new InterviewDtos.TurnResponse(
            turn.getTurnIndex(), turn.getRole(), turn.getTopic(), turn.getContent(),
            turn.isFollowUp(), turn.isHint(), turn.isSkipped()
        );
    }
}
