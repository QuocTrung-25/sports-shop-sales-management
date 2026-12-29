import { DatePipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, DestroyRef, OnInit, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { Router } from '@angular/router';
import { finalize, timer } from 'rxjs';
import { OrderConversation, SupportOrder } from '../../../core/models/order-support.model';
import { AuthService } from '../../../core/services/auth.service';
import { OrderSupportService } from '../../../core/services/order-support.service';
import { OrderSupportComponent } from '../../../shared/components/order-support/order-support.component';
import { NavbarComponent } from '../../../shared/components/navbar/navbar.component';

@Component({
  selector: 'app-seller-support',
  standalone: true,
  imports: [DatePipe, OrderSupportComponent, NavbarComponent],
  templateUrl: './seller-support.component.html'
})
export class SellerSupportComponent implements OnInit {
  private readonly auth = inject(AuthService);
  private readonly api = inject(OrderSupportService);
  private readonly router = inject(Router);
  private readonly destroyRef = inject(DestroyRef);

  readonly conversations = signal<OrderConversation[]>([]);
  readonly selection = signal<SupportOrder | null>(null);
  readonly loading = signal(false);
  readonly loaded = signal(false);
  readonly error = signal('');

  ngOnInit(): void {
    timer(0, 15_000).pipe(takeUntilDestroyed(this.destroyRef)).subscribe(() => this.refresh());
  }

  refresh(): void {
    const session = this.auth.session();
    if (!session || this.loading()) return;

    this.loading.set(true);
    this.api.inbox().pipe(
      takeUntilDestroyed(this.destroyRef),
      finalize(() => this.loading.set(false))
    ).subscribe({
      next: conversations => {
        if (this.auth.session() !== session) return;
        this.conversations.set(conversations);
        this.loaded.set(true);
        this.error.set('');
      },
      error: (error: HttpErrorResponse) => {
        if (this.auth.session() !== session) return;
        if (error.status === 401) {
          this.auth.clearSession();
          void this.router.navigate(['/login'], { queryParams: { returnTo: '/seller/order-support' } });
          return;
        }
        this.error.set(error.error?.detail || 'Không thể tải cuộc trò chuyện. Vui lòng thử lại.');
      }
    });
  }

  open(conversation: OrderConversation): void {
    this.selection.set({ id: conversation.orderId, orderCode: conversation.orderCode });
  }

  close(): void {
    this.selection.set(null);
    this.refresh();
  }
}
