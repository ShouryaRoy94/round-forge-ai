import { ChangeDetectionStrategy, Component, DestroyRef, OnInit, computed, inject, signal } from '@angular/core';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { InterviewApiService } from '../../core/interview-api.service';
import { InterviewSession, InterviewTurn } from '../../core/models';
import { FeedbackService } from '../../core/feedback.service';
import { apiUrl } from '../../core/api-config';

interface ChatMessage {
  role: 'CANDIDATE' | 'INTERVIEWER';
  content: string;
  topic?: string | null;
  hint?: boolean;
}

interface RecognitionEventLike {
  results: ArrayLike<{ isFinal: boolean; 0: { transcript: string } }>;
}

interface RecognitionLike {
  lang: string;
  interimResults: boolean;
  onresult: ((event: RecognitionEventLike) => void) | null;
  onerror: (() => void) | null;
  start(): void;
  stop(): void;
}

@Component({
  standalone: true,
  imports: [RouterLink],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="page">
      @if (session(); as current) {
        <header style="display:flex;justify-content:space-between;align-items:center;gap:1rem;flex-wrap:wrap">
          <div><h1 style="margin-bottom:.25rem">Live interview</h1><p class="muted" style="margin:0">{{ current.persona.replace('_', ' ') }} · {{ formatTime(elapsed()) }}</p></div>
          <div style="display:flex;gap:.5rem;flex-wrap:wrap">
            <button class="button secondary" (click)="togglePause()">{{ current.state.paused ? 'Resume' : 'Pause' }}</button>
            <button class="button secondary" (click)="requestHint()" [disabled]="busy()">Hint</button>
            <button class="button secondary" (click)="skip()" [disabled]="busy()">Skip</button>
            <button class="button secondary" (click)="toggleVoice()">Voice {{ voiceEnabled() ? 'on' : 'off' }}</button>
            <button class="button danger" (click)="endInterview()">End & evaluate</button>
          </div>
        </header>
        <div class="grid" style="grid-template-columns:minmax(210px,260px) minmax(0,1fr);align-items:start;margin-top:1rem">
          <aside class="card">
            <h2>Interview plan</h2>
            @for (topic of current.blueprint?.orderedTopics ?? []; track topic.topicIndex) {
              <p [class.muted]="topic.topicIndex !== current.state.currentTopicIndex">
                {{ topic.topicIndex + 1 }}. {{ topic.topic }}
                @if (topic.topicIndex === current.state.currentTopicIndex) { <span class="badge">Current</span> }
              </p>
            }
            <hr>
            <p class="muted">Questions: {{ current.state.turnCount }} · Hints: {{ current.state.hintsUsed }}</p>
            <p class="muted">Difficulty: {{ current.state.difficultyLevel }}</p>
          </aside>
          <section class="card">
            <div class="chat" aria-live="polite">
              @for (message of messages(); track $index) {
                <article class="bubble" [class.candidate]="message.role === 'CANDIDATE'" [class.interviewer]="message.role === 'INTERVIEWER'">
                  @if (message.hint) { <span class="badge">Hint</span> }
                  {{ message.content }}
                </article>
              }
              @if (busy()) { <p class="muted">Interviewer is thinking…</p> }
            </div>
            <label class="field">Your answer
              <textarea [value]="answer()" (input)="answer.set($any($event.target).value)" rows="5"
                placeholder="Explain your approach, trade-offs, and evidence…"
                [disabled]="busy() || current.state.paused"></textarea>
            </label>
            @if (voiceEnabled()) {
              <button class="button secondary" type="button" (click)="startDictation()">Dictate answer</button>
            }
            @defer (on interaction) {
              <details class="card" style="padding:.75rem;margin-bottom:1rem">
                <summary>Code & architecture scratchpad</summary>
                <label class="field">Optional code or architecture notes
                  <textarea [value]="codeNotes()" (input)="codeNotes.set($any($event.target).value)" rows="5"
                    placeholder="Paste code or sketch your design here"></textarea>
                </label>
                <button class="button secondary" type="button" (click)="evaluateScratchpad()" [disabled]="!codeNotes().trim()">Check code</button>
                @if (scratchpadResult()) {
                  <div class="muted">
                    <p>{{ scratchpadResult()?.scope }}</p>
                    <p><b>Complexity signals:</b> {{ scratchpadResult()?.complexitySignals?.join('; ') }}</p>
                    <p><b>Edge cases:</b> {{ scratchpadResult()?.edgeCaseChecks?.join('; ') }}</p>
                  </div>
                }
                <p class="muted">Notes are included with your next answer. Code is inspected as text and never executed.</p>
              </details>
            } @placeholder {
              <button class="button secondary" type="button">Open scratchpad</button>
            }
            <button class="button" (click)="sendAnswer()" [disabled]="busy() || current.state.paused || !answer().trim()">Send answer</button>
          </section>
        </div>
      } @else if (loadFailed()) {
        <section class="card"><p>Unable to load this interview. Review the notification and try again.</p><a routerLink="/dashboard">Back to dashboard</a></section>
      } @else { <p class="muted">Loading interview…</p> }
    </div>
  `,
})
export class LiveComponent implements OnInit {
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly api = inject(InterviewApiService);
  private readonly feedback = inject(FeedbackService);
  private readonly destroyRef = inject(DestroyRef);
  private timer?: ReturnType<typeof setInterval>;
  private sessionId = '';
  readonly session = signal<InterviewSession | null>(null);
  readonly messages = signal<ChatMessage[]>([]);
  readonly answer = signal('');
  readonly codeNotes = signal('');
  readonly scratchpadResult = signal<{
    complexitySignals: string[];
    edgeCaseChecks: string[];
    scope: string;
  } | null>(null);
  readonly busy = signal(false);
  readonly loadFailed = signal(false);
  readonly elapsed = signal(0);
  readonly voiceEnabled = signal(false);
  private recognition?: RecognitionLike;
  readonly sessionState = computed(() => this.session()?.state ?? null);

  ngOnInit() {
    this.sessionId = this.route.snapshot.paramMap.get('id') ?? '';
    this.api.get(this.sessionId).pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: session => {
        if (session.status === 'BLUEPRINT_READY') {
          this.api.start(this.sessionId).subscribe({
            next: turn => {
              this.messages.set([{ role: turn.role, content: turn.content, topic: turn.topic }]);
              this.api.get(this.sessionId).subscribe({
                next: updated => {
                  this.session.set(updated);
                  this.elapsed.set(updated.state.elapsedSeconds);
                  this.startTimer();
                },
                error: () => this.loadFailed.set(true),
              });
            },
            error: () => this.loadFailed.set(true),
          });
          return;
        }
        if (session.status === 'INTAKE_PARSED') {
          void this.router.navigate(['/interviews', this.sessionId, 'setup']);
          return;
        }
        this.session.set(session);
        this.elapsed.set(session.state.elapsedSeconds);
        this.api.turns(this.sessionId).subscribe({
          next: turns => {
            this.messages.set(turns.map(turn => ({
              role: turn.role,
              content: turn.content,
              topic: turn.topic,
              hint: turn.hint,
            })));
            if (!session.state.paused && session.status === 'IN_PROGRESS') {
              this.startTimer();
            }
          },
          error: () => this.loadFailed.set(true),
        });
      },
      error: () => this.loadFailed.set(true),
    });
  }

  sendAnswer() {
    const text = this.answer().trim();
    if (!text || this.busy()) return;
    this.messages.update(messages => [...messages, { role: 'CANDIDATE', content: text }]);
    this.answer.set('');
    const notes = this.codeNotes();
    this.codeNotes.set('');
    this.messages.update(messages => [...messages, { role: 'INTERVIEWER', content: '' }]);
    this.busy.set(true);
    const token = sessionStorage.getItem('roundforge.accessToken') ?? '';
    fetch(apiUrl(`/api/interviews/${this.sessionId}/turns/stream`), {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        'Authorization': `Bearer ${token}`,
        'X-Correlation-ID': globalThis.crypto?.randomUUID?.() ?? `${Date.now()}`,
      },
      body: JSON.stringify({ answer: text, codeOrNotes: notes || null }),
    }).then(async response => {
      if (!response.ok || !response.body) {
        throw new Error(`Request failed (${response.status})`);
      }
      const reader = response.body.getReader();
      const decoder = new TextDecoder();
      let buffer = '';
      while (true) {
        const { value, done } = await reader.read();
        if (done) break;
        buffer += decoder.decode(value, { stream: true });
        const blocks = buffer.split(/\r?\n\r?\n/);
        buffer = blocks.pop() ?? '';
        for (const block of blocks) {
          const data = block.split(/\r?\n/).find(line => line.startsWith('data:'))?.slice(5).trim();
          if (!data) continue;
          const event = JSON.parse(data) as { type: string; content: string };
          if (event.type === 'token') {
            this.messages.update(messages => messages.map((message, index) =>
              index === messages.length - 1
                ? { ...message, content: message.content + event.content }
                : message,
            ));
          } else if (event.type === 'error') {
            this.feedback.showToast(event.content);
            this.messages.update(messages =>
              messages.at(-1)?.content === '' ? messages.slice(0, -1) : messages,
            );
          }
        }
      }
      const lastMessage = this.messages().at(-1)?.content;
      if (this.voiceEnabled() && lastMessage) {
        window.speechSynthesis?.speak(new SpeechSynthesisUtterance(lastMessage));
      }
      this.api.get(this.sessionId).subscribe({
        next: session => {
          this.session.set(session);
          this.elapsed.set(session.state.elapsedSeconds);
          if (session.status === 'EVALUATING' || session.status === 'COMPLETED') {
            void this.router.navigate(['/interviews', this.sessionId, 'report']);
          }
        },
        error: () => this.loadFailed.set(true),
      });
    }).catch(() => {
      this.messages.update(messages =>
        messages.at(-1)?.content === '' ? messages.slice(0, -1) : messages,
      );
      this.feedback.showToast('The interviewer response failed. Reload the interview and try again.');
    })
      .finally(() => this.busy.set(false));
  }

  requestHint() {
    this.busy.set(true);
    this.api.hint(this.sessionId).subscribe({
      next: turn => {
        this.messages.update(messages => [...messages, {
          role: 'INTERVIEWER', content: turn.content, topic: turn.topic, hint: true,
        }]);
        this.refreshSession();
      },
      error: () => this.busy.set(false),
      complete: () => this.busy.set(false),
    });
  }

  evaluateScratchpad() {
    const code = this.codeNotes().trim();
    if (!code) return;
    this.api.evaluateCode(this.sessionId, code, 'text').subscribe({
      next: result => this.scratchpadResult.set(result),
      error: () => this.scratchpadResult.set(null),
    });
  }

  skip() {
    this.api.skip(this.sessionId).subscribe({
      next: turn => {
        this.messages.update(messages => [...messages, {
          role: 'CANDIDATE', content: turn.skippedTurn.content, topic: turn.skippedTurn.topic,
        }]);
        if (turn.nextTurn) {
          this.messages.update(messages => [...messages, {
            role: 'INTERVIEWER', content: turn.nextTurn!.content, topic: turn.nextTurn!.topic,
          }]);
        }
        this.refreshSession();
      },
      error: () => this.busy.set(false),
      complete: () => this.busy.set(false),
    });
    this.busy.set(true);
  }

  togglePause() {
    const paused = this.session()?.state.paused ?? false;
    const request = paused ? this.api.resume(this.sessionId) : this.api.pause(this.sessionId);
    request.subscribe({
      next: session => {
        this.session.set(session);
        if (session.state.paused) this.stopTimer();
        else this.startTimer();
      },
      error: () => this.loadFailed.set(true),
    });
  }

  endInterview() {
    this.api.end(this.sessionId).subscribe({
      next: () => void this.router.navigate(['/interviews', this.sessionId, 'report']),
      error: () => this.loadFailed.set(true),
    });
  }

  toggleVoice() {
    const enabled = !this.voiceEnabled();
    this.voiceEnabled.set(enabled);
    if (!enabled) {
      this.recognition?.stop();
      this.recognition = undefined;
      window.speechSynthesis?.cancel();
    }
  }

  startDictation() {
    const browserWindow = window as Window & {
      SpeechRecognition?: new () => RecognitionLike;
      webkitSpeechRecognition?: new () => RecognitionLike;
    };
    const Recognition = browserWindow.SpeechRecognition ?? browserWindow.webkitSpeechRecognition;
    if (!Recognition) {
      this.feedback.showToast('Speech recognition is not supported in this browser.');
      return;
    }
    const recognition = new Recognition();
    recognition.lang = navigator.language;
    recognition.interimResults = false;
    recognition.onresult = event => {
      let transcript = '';
      for (let index = 0; index < event.results.length; index++) {
        const result = event.results[index];
        if (result?.isFinal) transcript += result[0].transcript;
      }
      if (transcript) this.answer.update(value => `${value}${value ? ' ' : ''}${transcript.trim()}`);
    };
    recognition.onerror = () => this.feedback.showToast('Speech recognition stopped. You can continue typing.');
    this.recognition = recognition;
    recognition.start();
  }

  formatTime(totalSeconds: number) {
    const minutes = Math.floor(totalSeconds / 60).toString().padStart(2, '0');
    const seconds = (totalSeconds % 60).toString().padStart(2, '0');
    return `${minutes}:${seconds}`;
  }

  private refreshSession() {
    this.api.get(this.sessionId).subscribe({
      next: session => {
        this.session.set(session);
        this.elapsed.set(session.state.elapsedSeconds);
        if (session.status === 'EVALUATING' || session.status === 'COMPLETED') {
          void this.router.navigate(['/interviews', this.sessionId, 'report']);
        }
      },
      error: () => this.loadFailed.set(true),
    });
  }

  private startTimer() {
    this.stopTimer();
    this.timer = setInterval(() => this.elapsed.update(value => value + 1), 1000);
    this.destroyRef.onDestroy(() => this.stopTimer());
  }

  private stopTimer() {
    if (this.timer) clearInterval(this.timer);
  }
}
