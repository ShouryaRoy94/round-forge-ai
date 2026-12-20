import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { FeedbackService } from './feedback.service';

@Component({
  selector: 'pg-feedback-outlet',
  standalone: true,
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (feedback.dialog(); as dialog) {
      <div class="modal-backdrop">
        <section class="alert-modal" role="alertdialog" aria-modal="true"
          aria-labelledby="feedback-dialog-title" aria-describedby="feedback-dialog-message">
          <h2 id="feedback-dialog-title">{{ dialog.title }}</h2>
          <p id="feedback-dialog-message">{{ dialog.message }}</p>
          <button class="button" (click)="feedback.closeDialog()">OK</button>
        </section>
      </div>
    }
    <div class="toast-stack" aria-live="polite" aria-relevant="additions">
      @for (toast of feedback.toasts(); track toast.id) {
        <div class="toast" role="alert">
          <span>{{ toast.message }}</span>
          <button type="button" aria-label="Dismiss notification"
            (click)="feedback.dismissToast(toast.id)">×</button>
        </div>
      }
    </div>
  `,
})
export class FeedbackOutletComponent {
  readonly feedback = inject(FeedbackService);
}
