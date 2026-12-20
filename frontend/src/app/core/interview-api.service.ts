import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import {
  CandidateContext,
  EvaluationReport,
  InterviewSession,
  InterviewTurn,
  ReportStatus,
} from './models';
import { apiUrl } from './api-config';

export interface IntakePayload {
  resumeText: string;
  jobDescription: string;
  mode: InterviewSession['mode'];
  difficulty: InterviewSession['difficulty'];
  persona: InterviewSession['persona'];
  durationMinutes: number;
  questionBudget: number;
}

@Injectable({ providedIn: 'root' })
export class InterviewApiService {
  private readonly http = inject(HttpClient);
  private readonly base = apiUrl('/api/interviews');

  list() {
    return this.http.get<InterviewSession[]>(this.base);
  }

  get(id: string) {
    return this.http.get<InterviewSession>(`${this.base}/${id}`);
  }

  intake(payload: IntakePayload) {
    return this.http.post<InterviewSession>(`${this.base}/intake`, payload);
  }

  intakePdf(payload: IntakePayload, file: File) {
    const formData = new FormData();
    const request = { ...payload, resumeText: '' };
    formData.append('request', new Blob([JSON.stringify(request)], { type: 'application/json' }));
    formData.append('resumeFile', file, file.name);
    return this.http.post<InterviewSession>(`${this.base}/intake/pdf`, formData);
  }

  evaluateCode(id: string, code: string, language: string) {
    return this.http.post<{
      complexitySignals: string[];
      edgeCaseChecks: string[];
      scope: string;
    }>(`${this.base}/${id}/scratchpad/evaluate`, { code, language });
  }

  saveContext(id: string, context: CandidateContext) {
    return this.http.put<InterviewSession>(`${this.base}/${id}/context`, { context });
  }

  createBlueprint(id: string, questionBudget: number) {
    return this.http.post<InterviewSession>(`${this.base}/${id}/blueprint`, { questionBudget });
  }

  start(id: string) {
    return this.http.post<InterviewTurn>(`${this.base}/${id}/start`, {});
  }

  turns(id: string) {
    return this.http.get<InterviewTurn[]>(`${this.base}/${id}/turns`);
  }

  hint(id: string) {
    return this.http.post<InterviewTurn>(`${this.base}/${id}/hint`, {});
  }

  skip(id: string) {
    return this.http.post<{ skippedTurn: InterviewTurn; nextTurn: InterviewTurn | null }>(
      `${this.base}/${id}/skip`,
      {},
    );
  }

  pause(id: string) {
    return this.http.post<InterviewSession>(`${this.base}/${id}/pause`, {});
  }

  resume(id: string) {
    return this.http.post<InterviewSession>(`${this.base}/${id}/resume`, {});
  }

  end(id: string) {
    return this.http.post<InterviewSession>(`${this.base}/${id}/end`, {});
  }

  report(id: string) {
    return this.http.get<ReportStatus>(`${this.base}/${id}/report`, { observe: 'response' });
  }

  saveChecklist(id: string, itemId: string, completed: boolean) {
    return this.http.patch<EvaluationReport>(
      `${this.base}/${id}/report/checklist/${encodeURIComponent(itemId)}`,
      { completed },
    );
  }

  reportExportUrl(id: string, format: 'pdf' | 'markdown') {
    return `${this.base}/${id}/report/export?format=${format}`;
  }
}
