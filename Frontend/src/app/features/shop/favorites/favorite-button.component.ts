import { Component, computed, inject, input, signal } from '@angular/core';
import { Router } from '@angular/router';
import { AuthService } from '../../../core/services/auth.service';
import { FavoritesService } from '../../../core/services/favorites.service';

@Component({
  selector: 'app-favorite-button',
  standalone: true,
  templateUrl: './favorite-button.component.html',
  host: { class: 'd-block' }
})
export class FavoriteButtonComponent {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  readonly favorites = inject(FavoritesService);
  readonly productId = input.required<number>();
  readonly productName = input.required<string>();
  readonly showLabel = input(false);
  readonly available = computed(() => !this.auth.session() || this.auth.getRole() === 'ROLE_CUSTOMER');
  readonly saved = computed(() => this.favorites.has(this.productId()));
  readonly error = signal('');

  async toggle(): Promise<void> {
    const id = this.productId();
    const owner = this.auth.session();
    if (!owner) {
      const returnTo = this.router.createUrlTree(['/shop/product', id]).toString();
      void this.router.navigate(['/login'], { queryParams: { returnTo } });
      return;
    }
    if (owner.role !== 'ROLE_CUSTOMER' || this.favorites.busy()) return;

    this.error.set('');
    if (!this.favorites.ready() && !await this.favorites.refresh()) {
      this.error.set(this.favorites.error());
      return;
    }
    if (this.auth.session() !== owner || this.productId() !== id) return;
    const updated = await this.favorites.setFavorite(id, !this.saved());
    if (!updated && this.auth.session() === owner && this.productId() === id) {
      this.error.set(this.favorites.error());
    }
  }
}
