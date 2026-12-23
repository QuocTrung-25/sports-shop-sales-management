import { Component, OnInit, computed, signal } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';

import { UserRole, UserSummary } from '../../core/models/user.model';
import { AdminUserService } from '../../core/services/admin-user.service';

@Component({
  selector: 'app-admin-users',
  standalone: true,
  imports: [ReactiveFormsModule],
  templateUrl: './admin-users.component.html'
})
export class AdminUsersComponent implements OnInit {
  private readonly pageSize = 12;

  readonly users = signal<UserSummary[]>([]);
  readonly currentPage = signal(0);
  readonly pageCount = computed(() => Math.ceil(this.users().length / this.pageSize));
  readonly visibleUsers = computed(() => {
    const start = this.currentPage() * this.pageSize;
    return this.users().slice(start, start + this.pageSize);
  });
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

  constructor(private readonly adminService: AdminUserService) {}

  ngOnInit(): void {
    this.loadUsers();
  }

  loadUsers(): void {
    this.adminService.getUsers().subscribe({
      next: (list) => {
        this.users.set(list);
        this.currentPage.set(Math.min(this.currentPage(), Math.max(0, Math.ceil(list.length / this.pageSize) - 1)));
      },
      error: (err) => this.error.set(err?.error?.message || 'Không thể tải danh sách tài khoản.')
    });
  }

  goToPage(page: number): void {
    if (page >= 0 && page < this.pageCount()) {
      this.currentPage.set(page);
    }
  }

  createUser(): void {
    if (this.createForm.invalid) {
      this.createForm.markAllAsTouched();
      return;
    }
    this.error.set('');
    this.successMessage.set('');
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
        this.successMessage.set(`Đã tạo tài khoản "${created.username}" (${created.role}).`);
        this.createForm.reset({ username: '', email: '', fullName: '', phone: '', password: '', role: 'ROLE_SELLER' });
        this.currentPage.set(0);
        this.loadUsers();
      },
      error: (err) => this.error.set(err?.error?.message || 'Không thể tạo tài khoản.')
    });
  }

  toggleStatus(user: UserSummary): void {
    const nextStatus = !user.enabled;
    const actionLabel = nextStatus ? 'mở khóa' : 'khóa';
    if (!confirm(`Xác nhận ${actionLabel} tài khoản "${user.username}"?`)) {
      return;
    }
    this.error.set('');
    this.successMessage.set('');
    this.adminService.updateUserStatus(user.id, nextStatus).subscribe({
      next: (updated) => {
        this.successMessage.set(`Đã ${updated.enabled ? 'mở khóa' : 'khóa'} tài khoản "${updated.username}".`);
        this.loadUsers();
      },
      error: (err) => this.error.set(err?.error?.message || 'Không thể cập nhật trạng thái tài khoản.')
    });
  }
}
