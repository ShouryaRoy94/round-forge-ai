import { ChangeDetectionStrategy, Component, DestroyRef, OnInit, inject, signal } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { InterviewApiService } from '../../core/interview-api.service';
import { EvaluationReport, SessionStatus } from '../../core/models';
import { FeedbackService } from '../../core/feedback.service';

@Component({
  standalone: true,
  imports: [RouterLink],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="page">
      <a routerLink="/dashboard">← Dashboard</a>
      @if (report(); as result) {
        <header class="card" style="margin:1rem 0">
          <span class="badge">{{ result.hireSignal.replace('_', ' ') }}</span>
          <h1>{{ result.overallScore }}<small>/100</small></h1>
          <p class="muted">Rubric-backed feedback for your interview practice.</p>
          <button class="button secondary" (click)="exportReport('markdown')">Download Markdown</button>
          <button class="button" style="margin-left:.5rem" (click)="exportReport('pdf')">Download PDF</button>
        </header>
        <section class="card">
          <h2>Dimension scores</h2>
          @for (dimension of dimensions(); track dimension.label) {
            <div style="display:grid;grid-template-columns:190px 1fr 48px;gap:.75rem;align-items:center;margin:.9rem 0">
              <span>{{ dimension.label }}</span><div class="bar"><span [style.width.%]="dimension.score"></span></div><b>{{ dimension.score }}</b>
            </div>
          }
        </section>
        <section class="card" style="margin-top:1rem">
          <h2>Question-by-question feedback</h2>
          @for (item of result.questionFeedback; track item.turnIndex) {
            <details style="padding:1rem 0;border-bottom:1px solid #e8edf4">
              <summary><b>{{ item.topic }}</b></summary>
              <div class="grid" style="grid-template-columns:1fr 1fr;margin-top:1rem">
                <div><h3>Your answer</h3><p>{{ item.candidateAnswer }}</p></div>
                <div><h3>Ideal strong answer</h3><p>{{ item.idealAnswer }}</p></div>
              </div>
              <p><b>Strengths:</b> {{ item.strengths.join('; ') }}</p>
              <p><b>Missing points:</b> {{ item.missingPoints.join('; ') }}</p>
            </details>
          }
        </section>
        <section class="card" style="margin-top:1rem">
          <h2>Targeted study checklist</h2>
          @for (item of result.studyChecklist; track item.id) {
            <label style="display:flex;gap:.75rem;padding:.65rem 0">
              <input type="checkbox" [checked]="item.completed" (change)="toggle(item.id, $any($event.target).checked)">
              <span><b>{{ item.topic }}</b> — {{ item.action }}</span>
            </label>
          }
        </section>
        <section class="card" style="margin-top:1rem">
          <h2>Recurring gaps</h2>
          @for (gap of result.recurringGaps; track gap) { <p>• {{ gap }}</p> }
        </section>
      } @else if (status() === 'EVALUATING') {
        <section class="card" style="margin-top:1rem"><h1>Evaluation in progress</h1><p class="muted">Your transcript is being scored against its rubric. This page checks for the report automatically.</p></section>
      } @else if (loadFailed()) {
        <section class="card" style="margin-top:1rem"><p>Unable to load the report. Review the notification and try again.</p></section>
      } @else {
        <p class="muted">Loading report…</p>
      }
    </div>
  `,
})
export class ReportComponent implements OnInit {
  private readonly route = inject(ActivatedRoute);
  private readonly api = inject(InterviewApiService);
  private readonly feedback = inject(FeedbackService);
  private readonly destroyRef = inject(DestroyRef);
  private id = '';
  private pollTimer?: ReturnType<typeof setTimeout>;
  readonly report = signal<EvaluationReport | null>(null);
  readonly status = signal<SessionStatus | null>(null);
  readonly loadFailed = signal(false);
  readonly dimensions = signal<{ label: string; score: number }[]>([]);

  ngOnInit() {
    this.id = this.route.snapshot.paramMap.get('id') ?? '';
    this.destroyRef.onDestroy(() => {
      if (this.pollTimer) clearTimeout(this.pollTimer);
    });
    this.load();
  }

  toggle(itemId: string, completed: boolean) {
    this.api.saveChecklist(this.id, itemId, completed).subscribe({
      next: updated => {
        this.report.set(updated);
      },
      error: () => this.report.update(report => report ? { ...report } : report),
    });
  }

  exportReport(format: 'pdf' | 'markdown') {
    const token = sessionStorage.getItem('roundforge.accessToken') ?? '';
    fetch(this.api.reportExportUrl(this.id, format), {
      headers: { Authorization: `Bearer ${token}` },
    }).then(async response => {
      if (!response.ok) throw new Error('Export failed');
      const blob = await response.blob();
      const url = URL.createObjectURL(blob);
      const link = document.createElement('a');
      link.href = url;
      link.download = `round-forge-report.${format === 'markdown' ? 'md' : 'pdf'}`;
      link.click();
      URL.revokeObjectURL(url);
    }).catch(() => this.feedback.showToast('Unable to export the report. Please try again.'));
  }

  private load() {
    this.api.report(this.id).subscribe({
      next: response => {
        const body = response.body;
        if (!body) return;
        this.status.set(body.status);
        if (body.report) {
          this.report.set(body.report);
          this.dimensions.set([
            { label: 'Technical depth', score: body.report.dimensionScores.technicalDepth },
            { label: 'Problem solving', score: body.report.dimensionScores.problemSolving },
            { label: 'Communication clarity', score: body.report.dimensionScores.communicationClarity },
            { label: 'JD alignment', score: body.report.dimensionScores.jdAlignment },
          ]);
        } else if (body.status === 'EVALUATING') {
          this.pollTimer = setTimeout(() => this.load(), 2500);
        } else {
          this.loadFailed.set(true);
          this.feedback.showToast(body.status === 'FAILED'
            ? 'Evaluation failed. Please retry evaluation or contact support.'
            : 'No evaluation report is available for this interview.');
        }
      },
      error: () => this.loadFailed.set(true),
    });
  }
}
