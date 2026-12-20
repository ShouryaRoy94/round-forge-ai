export type InterviewMode =
  | 'TECHNICAL'
  | 'SYSTEM_DESIGN'
  | 'BEHAVIORAL'
  | 'PROJECT_DEEP_DIVE'
  | 'MIXED';
export type Difficulty = 'JUNIOR' | 'MID' | 'SENIOR' | 'STAFF';
export type Persona = 'SUPPORTIVE_MENTOR' | 'STRICT_BAR_RAISER' | 'HIRING_MANAGER';
export type SessionStatus =
  | 'DRAFT'
  | 'INTAKE_PARSED'
  | 'BLUEPRINT_READY'
  | 'IN_PROGRESS'
  | 'EVALUATING'
  | 'COMPLETED'
  | 'FAILED'
  | 'ABANDONED';

export interface CandidateContext {
  extractedSkills: string[];
  claimedProjects: {
    name: string;
    description: string;
    claimedMetrics: string[];
    technologies: string[];
  }[];
  yearsExperience: number;
  skillGaps: {
    skill: string;
    jobRequirement: string;
    resumeEvidence: string | null;
    gapDescription: string;
  }[];
  resumeProbes: { resumeBullet: string; probeObjective: string }[];
}

export interface TopicPlan {
  topicIndex: number;
  topic: string;
  progressionStage: string;
  questionCount: number;
  targetDifficulty: Difficulty;
  objectives: string[];
  rubric: {
    strongSignals: string[];
    acceptableSignals: string[];
    weakSignals: string[];
  };
}

export interface InterviewBlueprint {
  orderedTopics: TopicPlan[];
  totalQuestionBudget: number;
  estimatedDurationMinutes: number;
  maxFollowUpsPerTopic: number;
}

export interface SessionState {
  currentTopicIndex: number;
  questionsAskedInTopic: number;
  followUpCount: number;
  maxFollowUpsPerTopic: number;
  hintsUsed: number;
  difficultyLevel: Difficulty;
  turnCount: number;
  elapsedSeconds: number;
  paused: boolean;
}

export interface InterviewSession {
  id: string;
  title: string;
  status: SessionStatus;
  mode: InterviewMode;
  difficulty: Difficulty;
  persona: Persona;
  durationMinutes: number;
  candidateContext: CandidateContext | null;
  blueprint: InterviewBlueprint | null;
  state: SessionState;
  createdAtEpochMillis: number;
}

export interface InterviewTurn {
  turnIndex: number;
  role: 'CANDIDATE' | 'INTERVIEWER';
  topic: string | null;
  content: string;
  followUp: boolean;
  hint: boolean;
  skipped: boolean;
}

export interface EvaluationReport {
  sessionId: string;
  overallScore: number;
  hireSignal: 'STRONG_HIRE' | 'HIRE' | 'LEAN_HIRE' | 'NO_HIRE';
  dimensionScores: {
    technicalDepth: number;
    problemSolving: number;
    communicationClarity: number;
    jdAlignment: number;
  };
  questionFeedback: {
    turnIndex: number;
    topic: string;
    candidateAnswer: string;
    strengths: string[];
    missingPoints: string[];
    hintsUsed: number;
    idealAnswer: string;
  }[];
  studyChecklist: { id: string; topic: string; action: string; completed: boolean }[];
  recurringGaps: string[];
}

export interface ReportStatus {
  status: SessionStatus;
  report: EvaluationReport | null;
}
