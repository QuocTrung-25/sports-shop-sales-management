import { HttpErrorResponse } from '@angular/common/http';
import { computed, effect, inject, Injectable, signal, untracked } from '@angular/core';
import { Router } from '@angular/router';
import { firstValueFrom, Observable } from 'rxjs';
import { CartLine, CartResponse } from '../models/cart.model';
import { AuthResponse } from '../models/user.model';
import { AuthService } from './auth.service';

@Injectable({ providedIn: 'root' })
export class CartService {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly buyer = computed(() => {
    const session = this.auth.session();
    return session?.role === 'ROLE_CUSTOMER' ? session : null;
  });
  private readonly snapshot = signal<{ owner: AuthResponse; items: CartLine[] } | null>(null);
  private readonly activity = signal<{ owner: AuthResponse; busy: boolean; error: string } | null>(null);
  private readonly cart = computed(() => {
    const snapshot = this.snapshot();
    return snapshot?.owner === this.buyer() ? snapshot : null;
  });
  private readonly currentActivity = computed(() => {
    const activity = this.activity();
    return activity?.owner === this.buyer() ? activity : null;
  });

  readonly busy = computed(() => this.currentActivity()?.busy ?? false);
  readonly error = computed(() => this.currentActivity()?.error ?? '');
  readonly ready = computed(() => this.cart() !== null);
  readonly lines = computed(() => this.cart()?.items ?? []);
  readonly count = computed(() => this.lines().reduce((total, line) => total + line.quantity, 0));
  readonly selectedLines = computed(() => this.lines().filter(line => line.selected));
  readonly selectedTotal = computed(() => this.selectedLines().reduce(
    (total, line) => total + Math.round(line.lineTotal * 100), 0
  ) / 100);

  constructor() {
    effect(() => {
      const buyer = this.buyer();
      untracked(() => {
        if (!buyer) {
          this.snapshot.set(null);
          this.activity.set(null);
        } else if (!this.ready()) {
          void this.refresh();
        }
      });
    }, { allowSignalWrites: true });
  }

  refresh(): Promise<boolean> {
    return this.request(headers => this.auth.getWithSession<CartResponse>('/cart', headers), true);
  }

  add(variantId: number, quantity: number): Promise<boolean> {
    return this.write('POST', '/cart/items', { variantId, quantity });
  }

  updateQuantity(itemId: number, quantity: number): Promise<boolean> {
    return this.write('PATCH', `/cart/items/${itemId}`, { quantity });
  }

  setSelected(itemId: number, selected: boolean): Promise<boolean> {
    return this.write('PATCH', `/cart/items/${itemId}`, { selected });
  }

  changeVariant(itemId: number, variantId: number): Promise<boolean> {
    return this.write('PATCH', `/cart/items/${itemId}`, { variantId });
  }

  remove(itemId: number): Promise<boolean> {
    return this.write('DELETE', `/cart/items/${itemId}`);
  }

  private write(method: 'POST' | 'PATCH' | 'DELETE', path: string, body?: object): Promise<boolean> {
    return this.request(headers => this.auth.writeWithSession<CartResponse>(method, path, body, headers));
  }

  private async request(
    send: (headers: Record<string, string>) => Observable<CartResponse>, refreshing = false
  ): Promise<boolean> {
    const owner = this.buyer();
    if (!owner || this.busy()) return false;
    this.activity.set({ owner, busy: true, error: '' });

    try {
      const response = await firstValueFrom(send(this.auth.accountHeaders(owner)));
      if (this.buyer() !== owner) return false;
      this.snapshot.set({ owner, items: response.items });
      this.activity.set({ owner, busy: false, error: '' });
      return true;
    } catch (error) {
      if (this.buyer() !== owner) return false;
      if (refreshing) this.snapshot.set(null);
      const detail = error instanceof HttpErrorResponse
        ? error.error?.detail ?? error.error?.message ?? error.error?.title
        : undefined;
      this.activity.set({ owner, busy: false, error: typeof detail === 'string' ? detail
        : (refreshing ? 'Không thể tải giỏ hàng. Vui lòng thử lại.' : 'Không thể cập nhật giỏ hàng. Vui lòng thử lại.') });
      if (error instanceof HttpErrorResponse && error.status === 401) {
        this.auth.clearSession();
        if (!refreshing || this.router.url === '/shop/cart') {
          void this.router.navigate(['/login'], { queryParams: { returnTo: this.router.url } });
        }
      }
      return false;
    }
  }
}
