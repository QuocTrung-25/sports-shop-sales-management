import { DatePipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { AfterViewInit, Component, DestroyRef, ElementRef, OnInit, ViewChild, computed, inject, input, output, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { finalize, timer } from 'rxjs';
import { OrderMessage, SupportOrder } from '../../../core/models/order-support.model';
import { AuthService } from '../../../core/services/auth.service';
import { OrderSupportService } from '../../../core/services/order-support.service';

@Component({
  selector: 'app-order-support',
  standalone: true,
  imports: [DatePipe, FormsModule],
  templateUrl: './order-support.component.html',
  styles: [`
    dialog {
      width: min(36rem, calc(100% - 2rem));
      max-height: calc(100dvh - 2rem);
      background: var(--bs-body-bg);
      color: var(--bs-body-color);
    }
    dialog::backdrop { background: rgb(0 0 0 / 40%); }
    .messages { height: min(38dvh, 22rem); overflow-y: auto; }
    .message { width: fit-content; max-width: 88%; }
    .message p { white-space: pre-wrap; overflow-wrap: anywhere; }
  `]
})
export class OrderSupportComponent implements OnInit, AfterViewInit {
  @ViewChild('dialog') private dialog!: ElementRef<HTMLDialogElement>;
  @ViewChild('transcript') private transcript?: ElementRef<HTMLElement>;

  private readonly api = inject(OrderSupportService);
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly destroyRef = inject(DestroyRef);

  readonly order = input.required<SupportOrder>();
  readonly staff = input(false);
  readonly closed = output<void>();
  readonly messages = signal<OrderMessage[]>([]);
  readonly loaded = signal(false);
  readonly cancelled = signal(false);
  readonly loading = signal(false);
  readonly loadError = signal('');
  readonly saving = signal(false);
  readonly sendError = signal('');
  readonly content = signal('');
  readonly canSend = computed(() => this.loaded() && !this.cancelled() && !this.saving() && !!this.content().trim());

  ngOnInit(): void {
    timer(0, 10_000).pipe(takeUntilDestroyed(this.destroyRef)).subscribe(() => this.refresh());
  }

  ngAfterViewInit(): void {
    this.dialog.nativeElement.showModal();
  }

  refresh(): void {
    const session = this.auth.session();
    if (!session || this.loading()) return;

    this.loading.set(true);
    this.api.history(this.order().id, this.staff()).pipe(
      takeUntilDestroyed(this.destroyRef),
      finalize(() => this.loading.set(false))
    ).subscribe({
      next: history => {
        if (this.auth.session() !== session) return;
        this.merge(history.messages);
        if (history.cancelled) this.cancelled.set(true);
        this.loadError.set('');
        this.loaded.set(true);
      },
      error: (error: HttpErrorResponse) => {
        if (this.auth.session() !== session || this.redirectIfExpired(error)) return;
        this.loadError.set(error.error?.detail || 'Không thể tải tin nhắn. Vui lòng thử lại.');
      }
    });
  }

  send(): void {
    const session = this.auth.session();
    if (!session || !this.canSend()) return;

    this.saving.set(true);
    this.sendError.set('');
    this.api.send(this.order().id, this.staff(), this.content().trim()).pipe(
      takeUntilDestroyed(this.destroyRef),
      finalize(() => this.saving.set(false))
    ).subscribe({
      next: message => {
        if (this.auth.session() !== session) return;
        this.content.set('');
        this.merge([message], true);
        this.refresh();
      },
      error: (error: HttpErrorResponse) => {
        if (this.auth.session() !== session || this.redirectIfExpired(error)) return;
        if (error.status === 409) {
          this.cancelled.set(true);
          return;
        }
        this.sendError.set(error.error?.detail || 'Không thể gửi tin nhắn. Vui lòng thử lại.');
      }
    });
  }

  private merge(incoming: OrderMessage[], scrollToEnd = false): void {
    const merged = new Map(this.messages().map(message => [message.id, message]));
    for (const message of incoming) merged.set(message.id, message);
    if (merged.size === this.messages().length) return;

    const log = this.transcript?.nativeElement;
    const wasAtEnd = log && log.scrollHeight - log.scrollTop - log.clientHeight < 40;
    this.messages.set([...merged.values()].sort((a, b) => a.id - b.id));
    if (log && (scrollToEnd || wasAtEnd)) {
      requestAnimationFrame(() => { log.scrollTop = log.scrollHeight; });
    }
  }

  private redirectIfExpired(error: HttpErrorResponse): boolean {
    if (error.status !== 401) return false;
    this.auth.clearSession();
    this.dialog.nativeElement.close();
    void this.router.navigate(['/login'], {
      queryParams: { returnTo: this.staff() ? '/seller/order-support' : '/account/orders' }
    });
    return true;
  }
}
