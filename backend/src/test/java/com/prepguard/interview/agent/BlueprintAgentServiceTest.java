package com.prepguard.interview.agent;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.prepguard.interview.domain.InterviewBlueprint;
import com.prepguard.interview.domain.InterviewTypes;
import java.util.List;
import org.junit.jupiter.api.Test;

class BlueprintAgentServiceTest {
    @Test
    void normalizesModelTopicIndexesToTheirOrderedZeroBasedPositions() {
        var rubric = new InterviewBlueprint.TopicRubric(
            List.of("clear signal"),
            List.of("partial signal"),
            List.of("missing signal")
        );
        var blueprint = new InterviewBlueprint(
            List.of(
                new InterviewBlueprint.TopicPlan(
                    1, "Warmup", "warmup", 1, InterviewTypes.Difficulty.MID,
                    List.of("intro"), rubric
                ),
                new InterviewBlueprint.TopicPlan(
                    2, "Deep dive", "resume", 1, InterviewTypes.Difficulty.MID,
                    List.of("ownership"), rubric
                )
            ),
            2,
            30,
            2
        );

        var normalized = BlueprintAgentService.withZeroBasedTopicIndexes(blueprint);

        assertEquals(
            List.of(0, 1),
            normalized.orderedTopics().stream()
                .map(InterviewBlueprint.TopicPlan::topicIndex)
                .toList()
        );
        assertEquals(
            List.of("Warmup", "Deep dive"),
            normalized.orderedTopics().stream()
                .map(InterviewBlueprint.TopicPlan::topic)
                .toList()
        );
    }
}
