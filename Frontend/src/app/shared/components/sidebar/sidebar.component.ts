import { Component } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { AuthService } from '../../../core/services/auth.service';

@Component({
  selector: 'app-sidebar',
  standalone: true,
  imports: [RouterLink],
  templateUrl: './sidebar.component.html'
})
export class SidebarComponent {
  constructor(public readonly auth: AuthService, private readonly router: Router) {}

  isActive(path: string, fragment?: string): boolean {
    const [currentPath, currentFragment] = this.router.url.split('#');
    const pathMatches = currentPath === path ||
      (path === '/admin/products' && currentPath.startsWith(`${path}/`));
    return pathMatches && (currentFragment || '') === (fragment || '');
  }
}
