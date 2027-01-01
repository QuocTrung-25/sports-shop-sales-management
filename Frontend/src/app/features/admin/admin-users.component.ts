import { Component, OnInit, computed, signal } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';

import { UserRole, UserSummary } from '../../core/models/user.model';
import { AdminUserService } from '../../core/services/admin-user.service';
import { NotificationService } from '../../core/services/notification.service';

@Component({
  selector: 'app-admin-users',
  standalone: true,
  imports: [ReactiveFormsModule],
  templateUrl: './admin-users.component.html'
})
export class AdminUsersComponent implements OnInit {
  private readonly pageSize = 12;

  readonly users = signal<UserSummary[]>([]);
  readonly searchTerm = signal('');
  readonly selectedRole = signal<UserRole>('ROLE_ADMIN');
  readonly roleOptions: { role: UserRole; label: string }[] = [
    { role: 'ROLE_ADMIN', label: 'Quản trị viên' },
    { role: 'ROLE_SELLER', label: 'Bán hàng' },
    { role: 'ROLE_CUSTOMER', label: 'Khách hàng' }
  ];
  readonly currentPage = signal(0);
  readonly roleCounts = computed(() => {
    const users = this.users();
    return {
      ROLE_ADMIN: users.filter(user => user.role === 'ROLE_ADMIN').length,
      ROLE_SELLER: users.filter(user => user.role === 'ROLE_SELLER').length,
      ROLE_CUSTOMER: users.filter(user => user.role === 'ROLE_CUSTOMER').length
    };
  });
  readonly selectedRoleLabel = computed(() =>
    this.roleOptions.find(option => option.role === this.selectedRole())?.label ?? ''
  );
  readonly filteredUsers = computed(() => {
    const query = this.searchTerm().trim().toLowerCase();
    return this.users().filter(user => {
      if (user.role !== this.selectedRole()) return false;
      if (!query) return true;
      const roleLabel = this.roleOptions.find(option => option.role === user.role)?.label.toLowerCase() ?? '';
      return user.username.toLowerCase().includes(query)
        || user.role.toLowerCase().includes(query)
        || roleLabel.includes(query);
    });
  });
  readonly pageCount = computed(() => Math.ceil(this.filteredUsers().length / this.pageSize));
  readonly visibleUsers = computed(() => {
    const start = this.currentPage() * this.pageSize;
    return this.filteredUsers().slice(start, start + this.pageSize);
  });
  readonly loading = signal(true);
  readonly creating = signal(false);
  readonly updatingUserId = signal<number | null>(null);
  readonly error = signal('');
  readonly successMessage = signal('');

  readonly createForm = new FormGroup({
    username: new FormControl('', { nonNullable: true, validators: Validators.required }),
    email: new FormControl('', { nonNullable: true, validators: [Validators.required, Validators.email] }),
    fullName: new FormControl('', { nonNullable: true, validators: Validators.required }),
    phone: new FormControl('', { nonNullable: true }),
    password: new FormControl('', { nonNullable: true, validators: [Validators.required, Validators.minLength(6)] }),
    role: new FormControl<UserRole>('ROLE_SELLER', { nonNullable: true, validators: Validators.required })
  });

  constructor(
    private readonly adminService: AdminUserService,
    private readonly notifications: NotificationService
  ) {}

  ngOnInit(): void {
    this.loadUsers();
  }

  loadUsers(): void {
    this.loading.set(true);
    this.adminService.getUsers().subscribe({
      next: (list) => {
        this.users.set(list);
        this.currentPage.set(Math.min(this.currentPage(), Math.max(0, Math.ceil(this.filteredUsers().length / this.pageSize) - 1)));
        this.loading.set(false);
      },
      error: (err) => {
        this.error.set(err?.error?.message || 'Không thể tải danh sách tài khoản.');
        this.loading.set(false);
      }
    });
  }

  setSearchTerm(value: string): void {
    this.searchTerm.set(value);
    this.currentPage.set(0);
  }

  setRole(role: UserRole): void {
    this.selectedRole.set(role);
    this.currentPage.set(0);
  }

  goToPage(page: number): void {
    if (page >= 0 && page < this.pageCount()) {
      this.currentPage.set(page);
    }
  }

  createUser(): void {
    if (this.creating()) return;
    if (this.createForm.invalid) {
      this.createForm.markAllAsTouched();
      return;
    }
    this.error.set('');
    this.successMessage.set('');
    this.creating.set(true);
    const raw = this.createForm.getRawValue();
    this.adminService.createUser({
      username: raw.username.trim(),
      email: raw.email.trim(),
      fullName: raw.fullName.trim(),
      phone: raw.phone.trim() || undefined,
      password: raw.password,
      role: raw.role
    }).subscribe({
      next: (created) => {
        this.creating.set(false);
        this.successMessage.set(`Đã tạo tài khoản "${created.username}" (${created.role}).`);
        this.notifications.show(`Đã tạo tài khoản "${created.username}".`, 'success');
        this.createForm.reset({ username: '', email: '', fullName: '', phone: '', password: '', role: 'ROLE_SELLER' });
        this.currentPage.set(0);
        this.loadUsers();
      },
      error: (err) => {
        this.creating.set(false);
        const message = err?.error?.message || 'Không thể tạo tài khoản.';
        this.error.set(message);
        this.notifications.show(message, 'danger');
      }
    });
  }

  toggleStatus(user: UserSummary): void {
    if (this.updatingUserId() !== null) return;
    if (user.role === 'ROLE_ADMIN' && user.enabled) {
      this.error.set('Không thể khóa tài khoản quản trị viên.');
      return;
    }
    const nextStatus = !user.enabled;
    const actionLabel = nextStatus ? 'mở khóa' : 'khóa';
    if (!confirm(`Xác nhận ${actionLabel} tài khoản "${user.username}"?`)) {
      return;
    }
    this.error.set('');
    this.successMessage.set('');
    this.updatingUserId.set(user.id);
    this.adminService.updateUserStatus(user.id, nextStatus).subscribe({
      next: (updated) => {
        this.updatingUserId.set(null);
        this.successMessage.set(`Đã ${updated.enabled ? 'mở khóa' : 'khóa'} tài khoản "${updated.username}".`);
        this.notifications.show(`Đã ${updated.enabled ? 'mở khóa' : 'khóa'} tài khoản "${updated.username}".`, 'success');
        this.loadUsers();
      },
      error: (err) => {
        this.updatingUserId.set(null);
        const message = err?.error?.message || 'Không thể cập nhật trạng thái tài khoản.';
        this.error.set(message);
        this.notifications.show(message, 'danger');
      }
    });
  }
}
