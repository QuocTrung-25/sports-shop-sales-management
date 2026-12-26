import { Component, ElementRef, HostListener, ViewChild, signal } from '@angular/core';
import { Router, RouterLink, RouterLinkActive } from '@angular/router';
import { finalize } from 'rxjs';
import { AuthService } from '../../../core/services/auth.service';
import { CartService } from '../../../core/services/cart.service';

@Component({
  selector: 'app-navbar',
  standalone: true,
  imports: [RouterLink, RouterLinkActive],
  templateUrl: './navbar.component.html'
})
export class NavbarComponent {
  @ViewChild('accountMenu') private accountMenu?: ElementRef<HTMLElement>;
  @ViewChild('accountTrigger') private accountTrigger?: ElementRef<HTMLButtonElement>;
  readonly accountMenuOpen = signal(false);
  readonly loggingOut = signal(false);
  readonly error = signal('');

  constructor(readonly auth: AuthService, readonly cart: CartService, private readonly router: Router) {}

  @HostListener('document:click', ['$event.target'])
  closeOnOutsideClick(target: Node | null): void {
    if (this.accountMenuOpen() && target && !this.accountMenu?.nativeElement.contains(target)) {
      this.accountMenuOpen.set(false);
    }
  }

  closeOnEscape(event: Event): void {
    if (!this.accountMenuOpen()) return;
    event.preventDefault();
    this.accountMenuOpen.set(false);
    this.accountTrigger?.nativeElement.focus();
  }

  logout(): void {
    this.accountMenuOpen.set(false);
    this.error.set('');
    this.loggingOut.set(true);
    this.auth.logout().pipe(finalize(() => this.loggingOut.set(false))).subscribe({
      next: () => this.router.navigateByUrl('/shop'),
      error: () => this.error.set('Không thể đăng xuất. Vui lòng thử lại.')
    });
  }
}
