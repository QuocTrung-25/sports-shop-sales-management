import { Component, OnInit, signal } from '@angular/core';
import { CurrencyPipe, DatePipe } from '@angular/common';
import { FormArray, FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';

import { CreateImportItemRequest, InventoryImport } from '../../core/models/inventory-import.model';
import { ProductVariant } from '../../core/models/sport-product.model';
import { InventoryService } from '../../core/services/inventory.service';
import { NotificationService } from '../../core/services/notification.service';
import { ProductService, SportOption } from '../../core/services/product.service';

type ImportMode = 'EXISTING' | 'NEW';
type ImportLineForm = FormGroup<{
  mode: FormControl<ImportMode>;
  variantId: FormControl<number | null>;
  productName: FormControl<string>;
  brand: FormControl<string>;
  sportId: FormControl<number | null>;
  category: FormControl<string>;
  basePrice: FormControl<number | null>;
  sizeLabel: FormControl<string>;
  priceOverride: FormControl<number | null>;
  minStockThreshold: FormControl<number>;
  quantity: FormControl<number>;
  unitCost: FormControl<number>;
}>;

@Component({
  selector: 'app-inventory-import',
  standalone: true,
  imports: [CurrencyPipe, DatePipe, ReactiveFormsModule],
  templateUrl: './inventory-import.component.html'
})
export class InventoryImportComponent implements OnInit {
  readonly variants = signal<ProductVariant[]>([]);
  readonly suppliers = signal<string[]>([]);
  readonly sports = signal<SportOption[]>([]);
  readonly imports = signal<InventoryImport[]>([]);
  readonly error = signal('');
  readonly supplierError = signal('');
  readonly sportsError = signal('');
  readonly successMessage = signal('');
  readonly lastReceipt = signal<InventoryImport | null>(null);
  readonly submitting = signal(false);
  private currentRequestId = this.generateRequestId();

  readonly importForm = new FormGroup({
    supplier: new FormControl('', { nonNullable: true, validators: Validators.required }),
    note: new FormControl('', { nonNullable: true }),
    items: new FormArray<ImportLineForm>([])
  });

  constructor(
    private readonly inventory: InventoryService,
    private readonly products: ProductService,
    private readonly notifications: NotificationService
  ) {
    this.addImportLine();
  }

  get importLines(): FormArray<ImportLineForm> {
    return this.importForm.controls.items;
  }

  ngOnInit(): void {
    this.loadVariants();
    this.loadImports();
    this.loadSuppliers();
    this.loadSports();
  }

  loadVariants(): void {
    this.inventory.getInventory().subscribe({
      next: (items) => this.variants.set(items),
      error: (err) => this.error.set(err?.error?.message || 'Không thể tải danh sách biến thể để nhập kho.')
    });
  }

  loadImports(): void {
    this.inventory.getImports().subscribe({
      next: (list) => this.imports.set(list),
      error: (err) => this.error.set(err?.error?.message || 'Không thể tải lịch sử phiếu nhập kho.')
    });
  }

  loadSuppliers(): void {
    this.supplierError.set('');
    this.inventory.getImportSuppliers().subscribe({
      next: (suppliers) => this.suppliers.set(suppliers),
      error: (err) => this.supplierError.set(err?.error?.message || 'Không thể tải gợi ý nhà cung cấp.')
    });
  }

  loadSports(): void {
    this.sportsError.set('');
    this.products.getSports().subscribe({
      next: (sports) => this.sports.set(sports),
      error: (err) => this.sportsError.set(err?.error?.message || 'Không thể tải danh sách môn thể thao.')
    });
  }

  addImportLine(): void {
    const line = new FormGroup({
      mode: new FormControl<ImportMode>('EXISTING', { nonNullable: true }),
      variantId: new FormControl<number | null>(null),
      productName: new FormControl('', { nonNullable: true }),
      brand: new FormControl('', { nonNullable: true }),
      sportId: new FormControl<number | null>(null),
      category: new FormControl('', { nonNullable: true }),
      basePrice: new FormControl<number | null>(null),
      sizeLabel: new FormControl('', { nonNullable: true }),
      priceOverride: new FormControl<number | null>(null),
      minStockThreshold: new FormControl(5, { nonNullable: true }),
      quantity: new FormControl(1, { nonNullable: true, validators: [Validators.required, Validators.min(1)] }),
      unitCost: new FormControl(0, { nonNullable: true, validators: [Validators.required, Validators.min(0)] })
    });
    this.importLines.push(line);
    this.setLineMode(this.importLines.length - 1, 'EXISTING');
  }

  setLineMode(index: number, mode: ImportMode): void {
    const line = this.importLines.at(index);
    line.controls.mode.setValue(mode);
    line.controls.variantId.setValidators(mode === 'EXISTING' ? Validators.required : null);
    line.controls.productName.setValidators(mode === 'NEW' ? Validators.required : null);
    line.controls.brand.setValidators(mode === 'NEW' ? Validators.required : null);
    line.controls.sportId.setValidators(mode === 'NEW' ? Validators.required : null);
    line.controls.category.setValidators(mode === 'NEW' ? Validators.required : null);
    line.controls.basePrice.setValidators(mode === 'NEW'
      ? [Validators.required, Validators.min(0)]
      : null);
    line.controls.sizeLabel.setValidators(mode === 'NEW' ? Validators.required : null);
    line.controls.priceOverride.setValidators(Validators.min(0));
    line.controls.minStockThreshold.setValidators(mode === 'NEW'
      ? [Validators.required, Validators.min(0)]
      : null);
    Object.values(line.controls).forEach(control => control.updateValueAndValidity({ emitEvent: false }));
    line.updateValueAndValidity({ emitEvent: false });
  }

  removeImportLine(index: number): void {
    if (this.importLines.length > 1) {
      this.importLines.removeAt(index);
    }
  }

  calculateImportTotal(): number {
    return this.importLines.controls.reduce((sum, ctrl) => {
      const quantity = Number(ctrl.controls.quantity.value) || 0;
      const unitCost = Number(ctrl.controls.unitCost.value) || 0;
      return sum + quantity * unitCost;
    }, 0);
  }

  submitImport(): void {
    if (this.submitting()) return;
    if (this.importForm.invalid) {
      this.importForm.markAllAsTouched();
      return;
    }

    this.error.set('');
    this.successMessage.set('');
    const raw = this.importForm.getRawValue();
    const supplier = raw.supplier.trim();
    if (!supplier) {
      this.importForm.controls.supplier.markAsTouched();
      this.error.set('Nhà cung cấp là bắt buộc.');
      return;
    }

    const items: CreateImportItemRequest[] = [];
    for (const line of raw.items) {
      const common = {
        quantity: Number(line.quantity),
        unitCost: Number(line.unitCost)
      };
      if (line.mode === 'EXISTING') {
        if (line.variantId == null) {
          this.error.set('Vui lòng chọn biến thể cho dòng hàng có sẵn.');
          return;
        }
        items.push({ mode: 'EXISTING', variantId: line.variantId, ...common });
        continue;
      }
      if (line.sportId == null || line.basePrice == null) {
        this.error.set('Vui lòng nhập đầy đủ thông tin sản phẩm mới.');
        return;
      }
      items.push({
        mode: 'NEW',
        newProduct: {
          name: line.productName.trim(),
          brand: line.brand.trim(),
          sportId: line.sportId,
          category: line.category,
          basePrice: Number(line.basePrice),
          sizeLabel: line.sizeLabel.trim(),
          ...(line.priceOverride != null ? { priceOverride: Number(line.priceOverride) } : {}),
          minStockThreshold: Number(line.minStockThreshold)
        },
        ...common
      });
    }

    this.submitting.set(true);
    this.inventory.createImport({
      supplier,
      note: raw.note.trim() || undefined,
      requestId: this.currentRequestId,
      items
    }, this.currentRequestId).subscribe({
      next: (receipt) => {
        this.submitting.set(false);
        this.lastReceipt.set(receipt);
        this.successMessage.set(`Đã lập phiếu nhập ${receipt.importCode} thành công.`);
        this.notifications.show(`Đã lập phiếu nhập ${receipt.importCode} thành công.`, 'success');
        this.currentRequestId = this.generateRequestId();
        this.importForm.reset({ supplier: '', note: '' });
        this.importLines.clear();
        this.addImportLine();
        this.loadVariants();
        this.loadImports();
        this.loadSuppliers();
      },
      error: (err) => {
        this.submitting.set(false);
        const message = err?.error?.message || 'Không thể lập phiếu nhập kho.';
        this.error.set(message);
        this.notifications.show(message, 'danger');
      }
    });
  }

  private generateRequestId(): string {
    return `IMP-${Date.now()}-${Math.random().toString(36).slice(2, 8)}`;
  }
}
