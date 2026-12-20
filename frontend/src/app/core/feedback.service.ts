import { Injectable, signal } from '@angular/core';

export interface ToastMessage {
  id: number;
  message: string;
}

export interface DialogMessage {
  title: string;
  message: string;
}

@Injectable({ providedIn: 'root' })
export class FeedbackService {
  readonly toasts = signal<ToastMessage[]>([]);
  readonly dialog = signal<DialogMessage | null>(null);
  private nextToastId = 0;

  showToast(message: string) {
    const id = ++this.nextToastId;
    this.toasts.update(items => [...items, { id, message }]);
    window.setTimeout(() => this.dismissToast(id), 6000);
  }

  dismissToast(id: number) {
    this.toasts.update(items => items.filter(item => item.id !== id));
  }

  showDialog(title: string, message: string) {
    this.dialog.set({ title, message });
  }

  closeDialog() {
    this.dialog.set(null);
  }
}
