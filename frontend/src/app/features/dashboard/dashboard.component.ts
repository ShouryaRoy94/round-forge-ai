import { ChangeDetectionStrategy, Component, OnInit, computed, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { RouterLink } from '@angular/router';
import { forkJoin, of } from 'rxjs';
import { catchError, map } from 'rxjs/operators';
import { InterviewApiService } from '../../core/interview-api.service';
import { EvaluationReport, InterviewSession } from '../../core/models';

@Component({
  standalone: true,
  imports: [DatePipe, RouterLink],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="page">
      <header style="display:flex;justify-content:space-between;align-items:center;gap:1rem;margin-bottom:1.5rem">
        <div><h1 style="margin-bottom:.25rem">Your interview practice</h1><p class="muted" style="margin-top:0">Build confidence with focused, adaptive practice.</p></div>
        <a class="button" routerLink="/interviews/new">Start new interview</a>
      </header>
      @if (loadFailed()) {
        <section class="card"><p>Could not load your sessions. Review the notification and try refreshing.</p></section>
      } @else {
      <section class="grid grid-4">
        <article class="card"><span class="muted">Total interviews</span><h2>{{ sessions().length }}</h2></article>
        <article class="card"><span class="muted">Average score</span><h2>{{ averageScore() }}<small>/100</small></h2></article>
        <article class="card"><span class="muted">Strongest dimension</span><h2 style="font-size:1.15rem">{{ strongestDimension() }}</h2></article>
        <article class="card"><span class="muted">Most frequent gap</span><h2 style="font-size:1.15rem">{{ frequentGap() }}</h2></article>
      </section>
      <section class="card" style="margin-top:1rem">
        <h2>Recent sessions</h2>
        @if (loading()) { <p class="muted">Loading sessions…</p> }
        @else if (sessions().length === 0) { <p class="muted">No interviews yet. Start your first practice session.</p> }
        @else {
          <div class="table-wrap">
            <table>
              <thead><tr><th>Interview</th><th>Mode</th><th>Status</th><th>Created</th><th></th></tr></thead>
              <tbody>
                @for (session of sessions(); track session.id) {
                  <tr>
                    <td>{{ session.title }}</td>
                    <td>{{ session.mode.replace('_', ' ') }}</td>
                    <td><span class="badge">{{ session.status.replace('_', ' ') }}</span></td>
                    <td>{{ session.createdAtEpochMillis | date:'mediumDate' }}</td>
                    <td>
                      @if (session.status === 'COMPLETED') {
                        <a [routerLink]="['/interviews', session.id, 'report']">View report</a>
                      } @else if (session.status === 'IN_PROGRESS' || session.status === 'BLUEPRINT_READY') {
                        <a [routerLink]="['/interviews', session.id]">Resume</a>
                      } @else if (session.status === 'INTAKE_PARSED') {
                        <a [routerLink]="['/interviews', session.id, 'setup']">Continue setup</a>
                      } @else {
                        <span class="muted">—</span>
                      }
                    </td>
                  </tr>
                }
              </tbody>
            </table>
          </div>
        }
      </section>
      <section class="card" style="margin-top:1rem">
        <h2>Score trend</h2>
        @if (scorePoints().length === 0) { <p class="muted">Complete an interview to see score trends and weak spots.</p> }
        @else {
          <div class="score-chart" role="list" aria-label="Interview score trend">
            @for (point of scorePoints(); track point.id) {
              <div class="score-point" role="listitem" [title]="'Interview score: ' + point.score + '/100'">
                <strong class="score-value">{{ point.score }}</strong>
                <div class="score-track" role="img" [attr.aria-label]="'Score: ' + point.score + ' out of 100'">
                  <span [style.height.%]="point.score"></span>
                </div>
                <small class="muted">#{{ point.serialNumber }}</small>
              </div>
            }
          </div>
        }
      </section>
      }
    </div>
  `,
})
export class DashboardComponent implements OnInit {
  private readonly api = inject(InterviewApiService);
  readonly sessions = signal<InterviewSession[]>([]);
  readonly reports = signal<EvaluationReport[]>([]);
  readonly loading = signal(true);
  readonly loadFailed = signal(false);
  readonly averageScore = computed(() => {
    const values = this.reports().map(report => report.overallScore);
    return values.length ? Math.round(values.reduce((sum, score) => sum + score, 0) / values.length) : '—';
  });
  readonly scorePoints = computed(() => {
    const createdAtBySessionId = new Map(
      this.sessions().map(session => [session.id, session.createdAtEpochMillis]),
    );
    return this.reports()
      .map(report => ({
        id: report.sessionId,
        score: report.overallScore,
        createdAt: createdAtBySessionId.get(report.sessionId) ?? 0,
      }))
      .filter(point => point.createdAt > 0)
      .sort((left, right) => left.createdAt - right.createdAt)
      .map((point, index) => ({ ...point, serialNumber: index + 1 }))
      .slice(-8);
  });
  readonly strongestDimension = computed(() => {
    const totals = new Map<string, number>();
    for (const report of this.reports()) {
      for (const [key, score] of Object.entries(report.dimensionScores)) {
        totals.set(key, (totals.get(key) ?? 0) + score);
      }
    }
    return [...totals.entries()]
      .sort((a, b) => b[1] - a[1])[0]?.[0]
      ?.replace(/([A-Z])/g, ' $1')
      .replace(/^./, character => character.toUpperCase()) ?? '—';
  });
  readonly frequentGap = computed(() => {
    const counts = new Map<string, number>();
    this.reports().flatMap(report => report.recurringGaps).forEach(gap => counts.set(gap, (counts.get(gap) ?? 0) + 1));
    return [...counts.entries()].sort((a, b) => b[1] - a[1])[0]?.[0] ?? '—';
  });

  ngOnInit() {
    this.api.list().subscribe({
      next: sessions => {
        this.sessions.set(sessions);
        const completed = sessions.filter(session => session.status === 'COMPLETED');
        if (completed.length === 0) {
          this.loading.set(false);
          return;
        }
        forkJoin(completed.map(session => this.api.report(session.id).pipe(
          map(response => response.body?.report ?? null),
          catchError(() => of(null)),
        ))).subscribe(reports => {
          this.reports.set(reports.filter((report): report is EvaluationReport => report !== null));
          this.loading.set(false);
        });
      },
      error: () => {
        this.loadFailed.set(true);
        this.loading.set(false);
      },
    });
  }
}
