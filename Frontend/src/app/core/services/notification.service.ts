import { Injectable, signal } from '@angular/core';

export type NotificationKind = 'success' | 'danger';

export interface NotificationMessage {
  id: number;
  message: string;
  kind: NotificationKind;
}

@Injectable({ providedIn: 'root' })
export class NotificationService {
  private nextId = 0;
  private readonly timers = new Map<number, ReturnType<typeof setTimeout>>();
  readonly notifications = signal<NotificationMessage[]>([]);

  show(message: string, kind: NotificationKind): void {
    const id = ++this.nextId;
    this.notifications.update(current => [...current, { id, message, kind }]);
    this.timers.set(id, setTimeout(() => this.dismiss(id), 5000));
  }

  dismiss(id: number): void {
    const timer = this.timers.get(id);
    if (timer) clearTimeout(timer);
    this.timers.delete(id);
    this.notifications.update(current => current.filter(notification => notification.id !== id));
  }
}
