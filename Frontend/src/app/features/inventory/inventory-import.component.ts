import { Component, OnInit, signal } from '@angular/core';
import { CurrencyPipe, DatePipe } from '@angular/common';
import { FormArray, FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';

import { InventoryImport } from '../../core/models/inventory-import.model';
import { ProductVariant } from '../../core/models/sport-product.model';
import { InventoryService } from '../../core/services/inventory.service';

type ImportLineForm = FormGroup<{
  variantId: FormControl<number | null>;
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
  readonly imports = signal<InventoryImport[]>([]);
  readonly error = signal('');
  readonly successMessage = signal('');
  readonly lastReceipt = signal<InventoryImport | null>(null);
  private currentRequestId = this.generateRequestId();

  readonly importForm = new FormGroup({
    supplier: new FormControl('', { nonNullable: true, validators: Validators.required }),
    note: new FormControl('', { nonNullable: true }),
    items: new FormArray<ImportLineForm>([])
  });

  constructor(private readonly inventory: InventoryService) {
    this.addImportLine();
  }

  get importLines(): FormArray<ImportLineForm> {
    return this.importForm.controls.items;
  }

  ngOnInit(): void {
    this.loadVariants();
    this.loadImports();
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

  addImportLine(): void {
    this.importLines.push(new FormGroup({
      variantId: new FormControl<number | null>(null, Validators.required),
      quantity: new FormControl(1, { nonNullable: true, validators: [Validators.required, Validators.min(1)] }),
      unitCost: new FormControl(0, { nonNullable: true, validators: [Validators.required, Validators.min(0)] })
    }));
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
    if (this.importForm.invalid) {
      this.importForm.markAllAsTouched();
      return;
    }

    this.error.set('');
    this.successMessage.set('');
    const raw = this.importForm.getRawValue();
    this.inventory.createImport({
      supplier: raw.supplier.trim(),
      note: raw.note.trim() || undefined,
      requestId: this.currentRequestId,
      items: raw.items.map(line => ({
        variantId: line.variantId!,
        quantity: Number(line.quantity),
        unitCost: Number(line.unitCost)
      }))
    }, this.currentRequestId).subscribe({
      next: (receipt) => {
        this.lastReceipt.set(receipt);
        this.successMessage.set(`Đã lập phiếu nhập ${receipt.importCode} thành công.`);
        this.currentRequestId = this.generateRequestId();
        this.importForm.reset({ supplier: '', note: '' });
        this.importLines.clear();
        this.addImportLine();
        this.loadVariants();
        this.loadImports();
      },
      error: (err) => this.error.set(err?.error?.message || 'Không thể lập phiếu nhập kho.')
    });
  }

  private generateRequestId(): string {
    return `IMP-${Date.now()}-${Math.random().toString(36).slice(2, 8)}`;
  }
}
