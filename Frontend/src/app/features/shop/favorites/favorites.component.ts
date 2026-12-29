import { CurrencyPipe } from '@angular/common';
import { Component, inject } from '@angular/core';
import { RouterLink } from '@angular/router';
import { FavoritesService } from '../../../core/services/favorites.service';

@Component({
  selector: 'app-favorites',
  standalone: true,
  imports: [CurrencyPipe, RouterLink],
  templateUrl: './favorites.component.html'
})
export class FavoritesComponent {
  readonly favorites = inject(FavoritesService);
}
