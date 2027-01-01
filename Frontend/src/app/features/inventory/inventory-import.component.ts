import { Component, OnInit, computed, signal } from '@angular/core';
import { CurrencyPipe, DatePipe } from '@angular/common';
import { FormArray, FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { RouterLink } from '@angular/router';

import { CreateImportItemRequest, InventoryImport } from '../../core/models/inventory-import.model';
import { InventorySupplier, SupplierProduct, SupplierProductVariant } from '../../core/models/inventory-supplier.model';
import { InventoryService } from '../../core/services/inventory.service';
import { NotificationService } from '../../core/services/notification.service';
import { ProductService, SportOption } from '../../core/services/product.service';

type ImportMode = 'EXISTING' | 'NEW';
type ImportLineForm = FormGroup<{
  mode: FormControl<ImportMode>;
  productId: FormControl<number | null>;
  variantId: FormControl<number | null>;
  productName: FormControl<string>;
  brand: FormControl<string>;
  sportId: FormControl<number | null>;
  category: FormControl<string>;
  sizeLabel: FormControl<string>;
  imageUrl: FormControl<string>;
  minStockThreshold: FormControl<number>;
  quantity: FormControl<number>;
  unitCost: FormControl<number>;
}>;

@Component({
  selector: 'app-inventory-import',
  standalone: true,
  imports: [CurrencyPipe, DatePipe, ReactiveFormsModule, RouterLink],
  templateUrl: './inventory-import.component.html'
})
export class InventoryImportComponent implements OnInit {
  readonly suppliers = signal<InventorySupplier[]>([]);
  readonly supplierProducts = signal<SupplierProduct[]>([]);
  readonly sports = signal<SportOption[]>([]);
  readonly imports = signal<InventoryImport[]>([]);
  readonly error = signal('');
  readonly supplierError = signal('');
  readonly sportsError = signal('');
  readonly successMessage = signal('');
  readonly lastReceipt = signal<InventoryImport | null>(null);
  readonly submitting = signal(false);
  readonly uploadingImageLines = signal<Set<number>>(new Set());
  readonly lineImageErrors = signal<Map<number, string>>(new Map());
  readonly supplierVariantCount = computed(() =>
    this.supplierProducts().reduce((count, product) => count + product.variants.length, 0));
  private currentRequestId = this.generateRequestId();

  readonly importForm = new FormGroup({
    supplierId: new FormControl<number | null>(null, Validators.required),
    note: new FormControl('', { nonNullable: true }),
    items: new FormArray<ImportLineForm>([])
  });
  private supplierProductsRequestId = 0;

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
    this.loadImports();
    this.loadSuppliers();
    this.loadSports();
  }

  loadImports(): void {
    this.inventory.getImports().subscribe({
      next: (list) => this.imports.set(list),
      error: (err) => this.error.set(err?.error?.message || 'Không thể tải lịch sử phiếu nhập kho.')
    });
  }

  loadSuppliers(): void {
    this.supplierError.set('');
    this.inventory.getSuppliers().subscribe({
      next: (suppliers) => this.suppliers.set(suppliers),
      error: (err) => this.supplierError.set(err?.error?.message || 'Không thể tải gợi ý nhà cung cấp.')
    });
  }

  onSupplierChanged(): void {
    const requestId = ++this.supplierProductsRequestId;
    const supplierId = this.importForm.controls.supplierId.value;
    this.supplierProducts.set([]);
    this.supplierError.set('');
    this.importLines.controls.forEach(line => {
      line.controls.productId.setValue(null);
      line.controls.variantId.setValue(null);
      line.controls.unitCost.setValue(0);
    });
    if (supplierId == null) return;

    this.inventory.getSupplierProducts(supplierId).subscribe({
      next: products => {
        if (requestId === this.supplierProductsRequestId) this.supplierProducts.set(products);
      },
      error: err => {
        if (requestId === this.supplierProductsRequestId) {
          this.supplierError.set(err?.error?.message || 'Không thể tải sản phẩm của nhà cung cấp.');
        }
      }
    });
  }

  productVariants(line: ImportLineForm): SupplierProductVariant[] {
    const productId = line.controls.productId.value;
    return this.supplierProducts().find(product => product.id === productId)?.variants ?? [];
  }

  selectProduct(index: number): void {
    const line = this.importLines.at(index);
    line.controls.variantId.setValue(null);
    line.controls.unitCost.setValue(0);
    line.controls.unitCost.markAsPristine();
  }

  private fillExistingUnitCost(line: ImportLineForm, variantId: number): void {
    const variant = this.productVariants(line).find(item => item.id === variantId);
    if (!variant) return;
    if (variant.basePrice != null) {
      line.controls.unitCost.setValue(variant.basePrice);
      return;
    }

    this.inventory.getVariantInventory(variantId).subscribe({
      next: details => {
        if (!this.importLines.controls.includes(line)
            || line.controls.variantId.value !== variantId
            || line.controls.unitCost.dirty) return;
        if (details.productBasePrice == null) {
          this.error.set('Không tìm thấy giá nhập cơ bản. Bạn có thể nhập đơn giá mới.');
          return;
        }
        line.controls.unitCost.setValue(details.productBasePrice);
      },
      error: error => {
        if (!this.importLines.controls.includes(line)
            || line.controls.variantId.value !== variantId
            || line.controls.unitCost.dirty) return;
        this.error.set(error?.error?.message || 'Không thể tải giá nhập cơ bản. Bạn vẫn có thể nhập đơn giá mới.');
      }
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
      productId: new FormControl<number | null>(null),
      variantId: new FormControl<number | null>(null),
      productName: new FormControl('', { nonNullable: true }),
      brand: new FormControl('', { nonNullable: true }),
      sportId: new FormControl<number | null>(null),
      category: new FormControl('', { nonNullable: true }),
      sizeLabel: new FormControl('', { nonNullable: true }),
      imageUrl: new FormControl('', { nonNullable: true }),
      minStockThreshold: new FormControl(5, { nonNullable: true }),
      quantity: new FormControl(1, { nonNullable: true, validators: [Validators.required, Validators.min(1)] }),
      unitCost: new FormControl(0, { nonNullable: true, validators: [Validators.required, Validators.min(0)] })
    });
    line.controls.variantId.valueChanges.subscribe(variantId => {
      if (variantId == null) return;
      line.controls.unitCost.markAsPristine();
      this.fillExistingUnitCost(line, variantId);
    });
    this.importLines.push(line);
    this.setLineMode(this.importLines.length - 1, 'EXISTING');
  }

  setLineMode(index: number, mode: ImportMode): void {
    const line = this.importLines.at(index);
    line.controls.mode.setValue(mode);
    line.controls.productId.setValidators(mode === 'EXISTING' ? Validators.required : null);
    line.controls.variantId.setValidators(mode === 'EXISTING' ? Validators.required : null);
    line.controls.productName.setValidators(mode === 'NEW' ? Validators.required : null);
    line.controls.brand.setValidators(mode === 'NEW' ? Validators.required : null);
    line.controls.sportId.setValidators(mode === 'NEW' ? Validators.required : null);
    line.controls.category.setValidators(mode === 'NEW' ? Validators.required : null);
    line.controls.sizeLabel.setValidators(mode === 'NEW' ? Validators.required : null);
    line.controls.imageUrl.setValidators(mode === 'NEW' ? Validators.required : null);
    line.controls.minStockThreshold.setValidators(mode === 'NEW'
      ? [Validators.required, Validators.min(0)]
      : null);
    Object.values(line.controls).forEach(control => control.updateValueAndValidity({ emitEvent: false }));
    line.updateValueAndValidity({ emitEvent: false });
  }

  uploadNewProductImage(event: Event, index: number): void {
    const input = event.currentTarget as HTMLInputElement;
    const image = input.files?.[0];
    input.value = '';
    if (!image) return;

    const uploading = new Set(this.uploadingImageLines());
    uploading.add(index);
    this.uploadingImageLines.set(uploading);
    const errors = new Map(this.lineImageErrors());
    errors.delete(index);
    this.lineImageErrors.set(errors);
    this.products.uploadImage(image).subscribe({
      next: response => {
        this.importLines.at(index).controls.imageUrl.setValue(response.imageUrl);
        const updatedErrors = new Map(this.lineImageErrors());
        updatedErrors.delete(index);
        this.lineImageErrors.set(updatedErrors);
        this.finishImageUpload(index);
      },
      error: error => {
        const updatedErrors = new Map(this.lineImageErrors());
        updatedErrors.set(index, error?.error?.message || 'Không thể tải ảnh lên.');
        this.lineImageErrors.set(updatedErrors);
        this.finishImageUpload(index);
      }
    });
  }

  private finishImageUpload(index: number): void {
    const uploading = new Set(this.uploadingImageLines());
    uploading.delete(index);
    this.uploadingImageLines.set(uploading);
  }

  removeImportLine(index: number): void {
    if (this.uploadingImageLines().size > 0) return;
    if (this.importLines.length > 1) {
      this.importLines.removeAt(index);
      const errors = new Map<number, string>();
      for (const [lineIndex, message] of this.lineImageErrors()) {
        if (lineIndex < index) errors.set(lineIndex, message);
        else if (lineIndex > index) errors.set(lineIndex - 1, message);
      }
      this.lineImageErrors.set(errors);
    }
  }

  calculateImportTotal(): number {
    return this.importLines.controls.reduce((sum, ctrl) => {
      const quantity = Number(ctrl.controls.quantity.value) || 0;
      const unitCost = Number(ctrl.controls.unitCost.value) || 0;
      return sum + quantity * unitCost;
    }, 0);
  }

  adminSalePrice(unitCost: number | null): number {
    return Math.round(((Number(unitCost) || 0) * 1.02 + Number.EPSILON) * 100) / 100;
  }

  submitImport(): void {
    if (this.submitting()) return;
    if (this.uploadingImageLines().size > 0) {
      this.error.set('Vui lòng đợi tải ảnh hoàn tất trước khi lưu phiếu nhập.');
      return;
    }
    if (this.importForm.invalid) {
      this.importForm.markAllAsTouched();
      return;
    }

    this.error.set('');
    this.successMessage.set('');
    const raw = this.importForm.getRawValue();
    const supplierId = raw.supplierId;
    if (supplierId == null) {
      this.importForm.controls.supplierId.markAsTouched();
      this.error.set('Vui lòng chọn nhà cung cấp.');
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
      if (line.sportId == null) {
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
          basePrice: Number(line.unitCost),
          sizeLabel: line.sizeLabel.trim(),
          minStockThreshold: Number(line.minStockThreshold),
          imageUrl: line.imageUrl.trim()
        },
        ...common
      });
    }

    this.submitting.set(true);
    this.inventory.createImport({
      supplierId,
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
        this.importForm.reset({ supplierId, note: '' });
        this.importLines.clear();
        this.addImportLine();
        this.onSupplierChanged();
        this.loadImports();
      },
      error: (err) => {
        this.submitting.set(false);
        const responseError = err?.error;
        const message = responseError?.message || responseError?.detail || responseError?.title
          || (typeof responseError === 'string' && responseError.trim() ? responseError : null)
          || err?.message || 'Không thể lập phiếu nhập kho.';
        this.error.set(message);
        this.notifications.show(message, 'danger');
      }
    });
  }

  private generateRequestId(): string {
    return `IMP-${Date.now()}-${Math.random().toString(36).slice(2, 8)}`;
  }
}
