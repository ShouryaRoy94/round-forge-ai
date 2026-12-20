import { ChangeDetectionStrategy, Component, OnInit, inject, signal } from '@angular/core';
import { FormField, form, max, maxLength, min, required } from '@angular/forms/signals';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router } from '@angular/router';
import { CandidateContext } from '../../core/models';
import { IntakePayload, InterviewApiService } from '../../core/interview-api.service';
import { FeedbackService } from '../../core/feedback.service';

interface SetupModel extends IntakePayload {}

@Component({
  standalone: true,
  imports: [FormField, FormsModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="page" style="max-width:820px">
      <h1>Set up your mock interview</h1>
      <p class="muted">Add your context, choose an interview style, then review what Round Forge extracted.</p>
      <div class="card" style="margin:1rem 0">
        <div style="display:flex;gap:.5rem;flex-wrap:wrap">
          @for (label of ['Resume', 'Job description', 'Preferences', 'Context review']; track $index) {
            <span class="badge" [style.background]="$index + 1 === step() ? '#4f46e5' : null"
              [style.color]="$index + 1 === step() ? 'white' : null">{{ $index + 1 }}. {{ label }}</span>
          }
        </div>
        @if (step() === 1) {
          <h2>Resume</h2>
          <label class="field">Paste resume text
            <textarea [formField]="setupForm.resumeText" placeholder="Paste your resume text here" rows="9"></textarea>
          </label>
          <div class="field" (dragover)="$event.preventDefault()" (drop)="dropResume($event)">
            <label for="resume-pdf">Or drop a PDF resume here, or browse to select one (8 MB max)</label>
            <input id="resume-pdf" type="file" accept="application/pdf" (change)="selectResume($event)">
            @if (resumeFile()) { <span class="badge">{{ resumeFile()?.name }}</span> }
          </div>
          <button class="button" (click)="nextFromResume()">Continue</button>
        } @else if (step() === 2) {
          <h2>Target job description</h2>
          <label class="field">Job description
            <textarea [formField]="setupForm.jobDescription" placeholder="Paste the role description" rows="10"></textarea>
          </label>
          <button class="button secondary" (click)="step.set(1)">Back</button>
          <button class="button" (click)="step.set(3)">Continue</button>
        } @else if (step() === 3) {
          <h2>Interview preferences</h2>
          <label class="field">Interview mode
            <select [formField]="setupForm.mode">
              <option value="MIXED">Mixed</option><option value="TECHNICAL">Technical</option>
              <option value="SYSTEM_DESIGN">System design</option><option value="BEHAVIORAL">Behavioral</option>
              <option value="PROJECT_DEEP_DIVE">Project deep-dive</option>
            </select>
          </label>
          <label class="field">Seniority / difficulty
            <select [formField]="setupForm.difficulty">
              <option value="JUNIOR">Junior</option><option value="MID">Mid</option>
              <option value="SENIOR">Senior</option><option value="STAFF">Staff</option>
            </select>
          </label>
          <label class="field">Interviewer persona
            <select [formField]="setupForm.persona">
              <option value="SUPPORTIVE_MENTOR">Supportive mentor</option>
              <option value="STRICT_BAR_RAISER">Strict bar raiser</option>
              <option value="HIRING_MANAGER">Hiring manager</option>
            </select>
          </label>
          <label class="field">Duration
            <input type="number" [formField]="setupForm.durationMinutes">
          </label>
          <label class="field">Question budget
            <input type="number" [formField]="setupForm.questionBudget">
          </label>
          <button class="button secondary" (click)="step.set(2)">Back</button>
          <button class="button" [disabled]="busy()" (click)="createIntake()">{{ busy() ? 'Reviewing context…' : 'Context Review' }}</button>
        } @else {
          <h2>Context review</h2>
          <p class="muted">Review and edit the details extracted from your resume and job description.</p>
          @if (candidateContext(); as context) {
            <section class="review-section">
              <header class="review-section-header">
                <div><h3>Skills</h3><p class="muted">Skills identified from your resume.</p></div>
                <button class="button secondary" type="button" (click)="addSkill()">Add skill</button>
              </header>
              @for (skill of context.extractedSkills; track $index) {
                <div class="review-row">
                  <input [value]="skill" [attr.aria-label]="'Skill ' + ($index + 1)"
                    (input)="updateSkill($index, $event)">
                  <button class="button secondary" type="button" (click)="removeSkill($index)">Remove</button>
                </div>
              } @empty { <p class="muted">No skills added.</p> }
            </section>

            <section class="review-section">
              <h3>Years of experience</h3>
              <label class="field">Estimated years
                <input type="number" min="0" step="0.5" [value]="context.yearsExperience"
                  (input)="updateYearsExperience($event)">
              </label>
            </section>

            <section class="review-section">
              <header class="review-section-header">
                <div><h3>Projects</h3><p class="muted">Projects and outcomes mentioned in your resume.</p></div>
                <button class="button secondary" type="button" (click)="addProject()">Add project</button>
              </header>
              @for (project of context.claimedProjects; track $index) {
                <article class="review-item">
                  <header class="review-section-header">
                    <h4>Project {{ $index + 1 }}</h4>
                    <button class="button secondary" type="button" (click)="removeProject($index)">Remove</button>
                  </header>
                  <label class="field">Name
                    <input [value]="project.name" (input)="updateProjectText($index, 'name', $event)">
                  </label>
                  <label class="field">Description
                    <textarea [value]="project.description" rows="3"
                      (input)="updateProjectText($index, 'description', $event)"></textarea>
                  </label>
                  <label class="field">Claimed metrics <span class="muted">One per line</span>
                    <textarea [value]="project.claimedMetrics.join('\n')" rows="2"
                      (input)="updateProjectLines($index, 'claimedMetrics', $event)"></textarea>
                  </label>
                  <label class="field">Technologies <span class="muted">One per line</span>
                    <textarea [value]="project.technologies.join('\n')" rows="2"
                      (input)="updateProjectLines($index, 'technologies', $event)"></textarea>
                  </label>
                </article>
              } @empty { <p class="muted">No projects added.</p> }
            </section>

            <section class="review-section">
              <header class="review-section-header">
                <div><h3>Skill gaps</h3><p class="muted">Job requirements with limited resume evidence.</p></div>
                <button class="button secondary" type="button" (click)="addSkillGap()">Add skill gap</button>
              </header>
              @for (gap of context.skillGaps; track $index) {
                <article class="review-item">
                  <header class="review-section-header">
                    <h4>Skill gap {{ $index + 1 }}</h4>
                    <button class="button secondary" type="button" (click)="removeSkillGap($index)">Remove</button>
                  </header>
                  <label class="field">Skill
                    <input [value]="gap.skill" (input)="updateSkillGap($index, 'skill', $event)">
                  </label>
                  <label class="field">Job requirement
                    <textarea [value]="gap.jobRequirement" rows="2"
                      (input)="updateSkillGap($index, 'jobRequirement', $event)"></textarea>
                  </label>
                  <label class="field">Resume evidence
                    <textarea [value]="gap.resumeEvidence ?? ''" rows="2"
                      (input)="updateSkillGap($index, 'resumeEvidence', $event)"></textarea>
                  </label>
                  <label class="field">Gap description
                    <textarea [value]="gap.gapDescription" rows="2"
                      (input)="updateSkillGap($index, 'gapDescription', $event)"></textarea>
                  </label>
                </article>
              } @empty { <p class="muted">No skill gaps identified.</p> }
            </section>

            <section class="review-section">
              <header class="review-section-header">
                <div><h3>Resume probes</h3><p class="muted">Resume bullets worth exploring in the interview.</p></div>
                <button class="button secondary" type="button" (click)="addResumeProbe()">Add probe</button>
              </header>
              @for (probe of context.resumeProbes; track $index) {
                <article class="review-item">
                  <header class="review-section-header">
                    <h4>Resume probe {{ $index + 1 }}</h4>
                    <button class="button secondary" type="button" (click)="removeResumeProbe($index)">Remove</button>
                  </header>
                  <label class="field">Resume bullet
                    <textarea [value]="probe.resumeBullet" rows="2"
                      (input)="updateResumeProbe($index, 'resumeBullet', $event)"></textarea>
                  </label>
                  <label class="field">Probe objective
                    <textarea [value]="probe.probeObjective" rows="2"
                      (input)="updateResumeProbe($index, 'probeObjective', $event)"></textarea>
                  </label>
                </article>
              } @empty { <p class="muted">No resume probes added.</p> }
            </section>
          }
          <button class="button secondary" (click)="step.set(3)">Back</button>
          <button class="button" [disabled]="busy()" (click)="launch()">{{ busy() ? 'Preparing interview…' : 'Save and start interview' }}</button>
        }
      </div>
    </div>
  `,
})
export class SetupComponent implements OnInit {
  private readonly api = inject(InterviewApiService);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);
  private readonly feedback = inject(FeedbackService);
  readonly step = signal(1);
  readonly busy = signal(false);
  readonly sessionId = signal('');
  readonly resumeFile = signal<File | null>(null);
  readonly candidateContext = signal<CandidateContext | null>(null);
  readonly setup = signal<SetupModel>({
    resumeText: '',
    jobDescription: '',
    mode: 'MIXED',
    difficulty: 'MID',
    persona: 'SUPPORTIVE_MENTOR',
    durationMinutes: 30,
    questionBudget: 8,
  });
  readonly setupForm = form(this.setup, path => {
    required(path.resumeText, { message: 'Resume text is required.' });
    maxLength(path.resumeText, 50000);
    required(path.jobDescription, { message: 'Job description is required.' });
    maxLength(path.jobDescription, 30000);
    min(path.durationMinutes, 5);
    max(path.durationMinutes, 180);
    min(path.questionBudget, 1);
    max(path.questionBudget, 30);
  });

  ngOnInit() {
    const id = this.route.snapshot.paramMap.get('id');
    if (!id) return;
    this.api.get(id).subscribe({
      next: session => {
        if (session.status !== 'INTAKE_PARSED' || !session.candidateContext) {
          void this.router.navigate(['/interviews', id]);
          return;
        }
        this.sessionId.set(id);
        this.candidateContext.set(session.candidateContext);
        this.setup.update(value => ({
          ...value,
          mode: session.mode,
          difficulty: session.difficulty,
          persona: session.persona,
          durationMinutes: session.durationMinutes,
        }));
        this.step.set(4);
      },
      error: () => void this.router.navigate(['/dashboard']),
    });
  }

  nextFromResume() {
    if (!this.setup().resumeText.trim() && !this.resumeFile()) {
      this.feedback.showDialog('Resume required', 'Paste your resume text or choose a PDF resume to continue.');
      return;
    }
    if (this.resumeFile() && this.resumeFile()!.size > 8 * 1024 * 1024) {
      this.feedback.showDialog('Resume file is too large', 'Choose a PDF resume that is 8 MB or smaller.');
      return;
    }
    this.step.set(2);
  }

  createIntake() {
    const value = this.setup();
    if (!value.jobDescription.trim()) {
      this.feedback.showDialog('Job description required', 'Paste the target job description to continue.');
      return;
    }
    this.busy.set(true);
    const request = this.resumeFile()
      ? this.api.intakePdf(value, this.resumeFile()!)
      : this.api.intake(value);
    request.subscribe({
      next: session => {
        this.sessionId.set(session.id);
        this.candidateContext.set(session.candidateContext);
        this.step.set(4);
        this.busy.set(false);
      },
      error: () => this.busy.set(false),
    });
  }

  selectResume(event: Event) {
    const input = event.target as HTMLInputElement;
    const file = input.files?.[0] ?? null;
    if (file && file.type !== 'application/pdf') {
      this.feedback.showDialog('Unsupported resume file', 'Choose a PDF file.');
      input.value = '';
      return;
    }
    this.resumeFile.set(file);
  }

  dropResume(event: DragEvent) {
    event.preventDefault();
    const file = event.dataTransfer?.files[0] ?? null;
    if (!file) return;
    if (file.type !== 'application/pdf') {
      this.feedback.showDialog('Unsupported resume file', 'Choose a PDF file.');
      return;
    }
    this.resumeFile.set(file);
  }

  launch() {
    const context = this.candidateContext();
    if (!context) {
      this.feedback.showDialog('Context unavailable', 'Return to the previous step and parse your resume again.');
      return;
    }
    if (!this.isValidContext(context)) {
      this.feedback.showDialog('Complete the context review', 'Fill in each added skill, project, skill gap, and resume probe, or remove entries you do not want to include.');
      return;
    }
    const id = this.sessionId();
    this.busy.set(true);
    this.api.saveContext(id, context).subscribe({
      next: () => this.api.createBlueprint(id, this.setup().questionBudget).subscribe({
        next: () => this.api.start(id).subscribe({
          next: () => void this.router.navigate(['/interviews', id]),
          error: () => this.busy.set(false),
        }),
        error: () => this.busy.set(false),
      }),
      error: () => this.busy.set(false),
    });
  }

  addSkill() {
    this.updateContext(context => ({ ...context, extractedSkills: [...context.extractedSkills, ''] }));
  }

  removeSkill(index: number) {
    this.updateContext(context => ({
      ...context,
      extractedSkills: context.extractedSkills.filter((_, itemIndex) => itemIndex !== index),
    }));
  }

  updateSkill(index: number, event: Event) {
    const value = this.inputValue(event);
    this.updateContext(context => ({
      ...context,
      extractedSkills: context.extractedSkills.map((skill, itemIndex) => itemIndex === index ? value : skill),
    }));
  }

  updateYearsExperience(event: Event) {
    const value = Number(this.inputValue(event));
    if (Number.isFinite(value) && value >= 0) {
      this.updateContext(context => ({ ...context, yearsExperience: value }));
    }
  }

  addProject() {
    this.updateContext(context => ({
      ...context,
      claimedProjects: [...context.claimedProjects, {
        name: '',
        description: '',
        claimedMetrics: [],
        technologies: [],
      }],
    }));
  }

  removeProject(index: number) {
    this.updateContext(context => ({
      ...context,
      claimedProjects: context.claimedProjects.filter((_, itemIndex) => itemIndex !== index),
    }));
  }

  updateProjectText(index: number, field: 'name' | 'description', event: Event) {
    const value = this.inputValue(event);
    this.updateContext(context => ({
      ...context,
      claimedProjects: context.claimedProjects.map((project, itemIndex) =>
        itemIndex === index ? { ...project, [field]: value } : project),
    }));
  }

  updateProjectLines(index: number, field: 'claimedMetrics' | 'technologies', event: Event) {
    const value = this.inputValue(event).split('\n').map(line => line.trim()).filter(Boolean);
    this.updateContext(context => ({
      ...context,
      claimedProjects: context.claimedProjects.map((project, itemIndex) =>
        itemIndex === index ? { ...project, [field]: value } : project),
    }));
  }

  addSkillGap() {
    this.updateContext(context => ({
      ...context,
      skillGaps: [...context.skillGaps, {
        skill: '',
        jobRequirement: '',
        resumeEvidence: null,
        gapDescription: '',
      }],
    }));
  }

  removeSkillGap(index: number) {
    this.updateContext(context => ({
      ...context,
      skillGaps: context.skillGaps.filter((_, itemIndex) => itemIndex !== index),
    }));
  }

  updateSkillGap(
    index: number,
    field: 'skill' | 'jobRequirement' | 'resumeEvidence' | 'gapDescription',
    event: Event
  ) {
    const value = this.inputValue(event);
    this.updateContext(context => ({
      ...context,
      skillGaps: context.skillGaps.map((gap, itemIndex) => {
        if (itemIndex !== index) return gap;
        if (field === 'resumeEvidence') return { ...gap, resumeEvidence: value || null };
        return { ...gap, [field]: value };
      }),
    }));
  }

  addResumeProbe() {
    this.updateContext(context => ({
      ...context,
      resumeProbes: [...context.resumeProbes, { resumeBullet: '', probeObjective: '' }],
    }));
  }

  removeResumeProbe(index: number) {
    this.updateContext(context => ({
      ...context,
      resumeProbes: context.resumeProbes.filter((_, itemIndex) => itemIndex !== index),
    }));
  }

  updateResumeProbe(index: number, field: 'resumeBullet' | 'probeObjective', event: Event) {
    const value = this.inputValue(event);
    this.updateContext(context => ({
      ...context,
      resumeProbes: context.resumeProbes.map((probe, itemIndex) =>
        itemIndex === index ? { ...probe, [field]: value } : probe),
    }));
  }

  private updateContext(update: (context: CandidateContext) => CandidateContext) {
    const context = this.candidateContext();
    if (context) this.candidateContext.set(update(context));
  }

  private inputValue(event: Event) {
    return (event.target as HTMLInputElement | HTMLTextAreaElement).value;
  }

  private isValidContext(context: CandidateContext) {
    return Number.isFinite(context.yearsExperience) && context.yearsExperience >= 0
      && context.extractedSkills.every(skill => skill.trim().length > 0)
      && context.claimedProjects.every(project =>
        project.name.trim().length > 0
        && project.description.trim().length > 0
        && project.claimedMetrics.every(metric => metric.trim().length > 0)
        && project.technologies.every(technology => technology.trim().length > 0))
      && context.skillGaps.every(gap =>
        gap.skill.trim().length > 0
        && gap.jobRequirement.trim().length > 0
        && gap.gapDescription.trim().length > 0)
      && context.resumeProbes.every(probe =>
        probe.resumeBullet.trim().length > 0
        && probe.probeObjective.trim().length > 0);
  }
}
