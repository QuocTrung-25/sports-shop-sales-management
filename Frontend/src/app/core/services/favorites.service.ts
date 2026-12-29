import { HttpErrorResponse } from '@angular/common/http';
import { computed, effect, inject, Injectable, signal, untracked } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { AuthResponse } from '../models/user.model';
import { AuthService } from './auth.service';

export interface FavoriteProduct {
  id: string;
  name: string;
  brand: string;
  basePrice: number;
  imageUrl: string | null;
  active: boolean;
}

interface FavoritesState {
  owner: AuthResponse;
  items: FavoriteProduct[] | null;
  busy: boolean;
  error: string;
}

@Injectable({ providedIn: 'root' })
export class FavoritesService {
  private readonly auth = inject(AuthService);
  private readonly state = signal<FavoritesState | null>(null);
  private readonly current = computed(() => {
    const state = this.state();
    return state?.owner === this.auth.session() ? state : null;
  });

  readonly items = computed(() => this.current()?.items ?? []);
  readonly ready = computed(() => this.current()?.items != null);
  readonly busy = computed(() => this.current()?.busy ?? false);
  readonly error = computed(() => this.current()?.error ?? '');
  private readonly ids = computed(() => new Set(this.items().map(product => product.id.toLowerCase())));

  constructor() {
    effect(() => {
      const session = this.auth.session();
      untracked(() => {
        if (session?.role === 'ROLE_CUSTOMER') {
          void this.refresh();
        } else {
          this.state.set(null);
        }
      });
    }, { allowSignalWrites: true });
  }

  has(productId: string): boolean {
    return this.ids().has(productId.toLowerCase());
  }

  refresh(): Promise<boolean> {
    return this.request();
  }

  setFavorite(productId: string, favorite: boolean): Promise<boolean> {
    return this.request({ productId, favorite });
  }

  private async request(change?: { productId: string; favorite: boolean }): Promise<boolean> {
    const owner = this.auth.session();
    if (owner?.role !== 'ROLE_CUSTOMER' || this.busy()) return false;

    const items = this.current()?.items ?? null;
    this.state.set({ owner, items, busy: true, error: '' });
    const headers = this.auth.accountHeaders(owner);

    try {
      const response = change
        ? this.auth.writeWithSession<FavoriteProduct[]>(change.favorite ? 'POST' : 'DELETE',
          `/favorites/${encodeURIComponent(change.productId)}`, undefined, headers)
        : this.auth.getWithSession<FavoriteProduct[]>('/favorites', headers);
      const favorites = await firstValueFrom(response);
      if (this.auth.session() !== owner) return false;
      this.state.set({ owner, items: favorites, busy: false, error: '' });
      return true;
    } catch (response) {
      if (this.auth.session() !== owner) return false;
      const error = response instanceof HttpErrorResponse && response.status === 404 && change?.favorite
        ? 'Sản phẩm không còn được bán.'
        : change ? 'Không thể cập nhật yêu thích. Vui lòng thử lại.' : 'Không thể tải danh sách yêu thích. Vui lòng thử lại.';
      this.state.set({ owner, items, busy: false, error });
      return false;
    }
  }
}
