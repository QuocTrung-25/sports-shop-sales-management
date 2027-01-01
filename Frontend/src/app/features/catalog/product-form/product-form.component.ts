import { DecimalPipe } from '@angular/common';
import { Component, EventEmitter, Input, OnChanges, OnInit, Output, SimpleChanges, signal } from '@angular/core';
import { AbstractControl, FormArray, FormControl, FormGroup, ReactiveFormsModule, ValidationErrors, Validators } from '@angular/forms';

import { ProductSalesChannel, ProductVariant, SportProduct } from '../../../core/models/sport-product.model';
import { ProductService, SportOption } from '../../../core/services/product.service';

type VariantFormGroup = FormGroup<{
  id: FormControl<number | null>;
  sku: FormControl<string>;
  sizeLabel: FormControl<string>;
  priceOverride: FormControl<number | null>;
  stock: FormControl<number>;
}>;

function variantPricesMustExceedBasePrice(control: AbstractControl): ValidationErrors | null {
  const basePrice = Number(control.get('basePrice')?.value);
  const variants = control.get('variants') as FormArray<VariantFormGroup> | null;
  if (!variants || !Number.isFinite(basePrice)) return null;
  return variants.controls.some(variant => {
    const priceOverride = variant.controls.priceOverride.value;
    return priceOverride != null && Number(priceOverride) <= basePrice;
  }) ? { priceOverrideMustExceedBasePrice: true } : null;
}

@Component({
  selector: 'app-product-form',
  standalone: true,
  imports: [DecimalPipe, ReactiveFormsModule],
  templateUrl: './product-form.component.html'
})
export class ProductFormComponent implements OnChanges, OnInit {

  @Input() editingProduct: SportProduct | null = null;
  @Input() serverError = '';
  @Input() saving = false;
  @Input() allowStockEdit = true;
  @Output() readonly productSaved = new EventEmitter<SportProduct>();
  @Output() readonly cancelled = new EventEmitter<void>();

  readonly sports = signal<SportOption[]>([]);
  readonly sportsError = signal('');
  readonly imageUploading = signal(false);
  readonly imageError = signal('');

  readonly form = new FormGroup({
    name: new FormControl('', { nonNullable: true, validators: Validators.required }),
    type: new FormControl('EQUIPMENT', { nonNullable: true, validators: Validators.required }),
    sport: new FormControl('', { nonNullable: true }),
    brand: new FormControl('', { nonNullable: true }),
    basePrice: new FormControl(0, {
      nonNullable: true,
      validators: [Validators.required, Validators.min(0)]
    }),
    salesChannel: new FormControl<ProductSalesChannel>('BOTH', { nonNullable: true, validators: Validators.required }),
    imageUrl: new FormControl('', { nonNullable: true, validators: Validators.required }),
    description: new FormControl('', { nonNullable: true }),
    variants: new FormArray<VariantFormGroup>([])
  }, { validators: variantPricesMustExceedBasePrice });

  constructor(private readonly productService: ProductService) {
    this.addVariant();
  }

  uploadImage(event: Event): void {
    const input = event.currentTarget as HTMLInputElement;
    const image = input.files?.[0];
    input.value = '';
    if (!image) return;
    this.imageError.set('');
    this.imageUploading.set(true);
    this.productService.uploadImage(image).subscribe({
      next: response => {
        this.form.controls.imageUrl.setValue(response.imageUrl);
        this.imageUploading.set(false);
      },
      error: error => {
        this.imageError.set(error?.error?.message || 'Không thể tải ảnh lên.');
        this.imageUploading.set(false);
      }
    });
  }

  ngOnInit(): void {
    this.productService.getSports().subscribe({
      next: sports => this.sports.set(sports),
      error: () => this.sportsError.set('Không thể tải danh mục môn thể thao.')
    });
  }

  get variantsArray(): FormArray<VariantFormGroup> {
    return this.form.controls.variants;
  }

  get isSellerPricing(): boolean {
    return this.editingProduct ? this.editingProduct.sellerId != null : this.allowStockEdit;
  }

  get adminOnlineOnly(): boolean {
    return this.editingProduct ? this.editingProduct.sellerId == null : !this.allowStockEdit;
  }

  platformPrice(priceOverride: number | null): number {
    const salePrice = priceOverride ?? this.form.controls.basePrice.value;
    const multiplier = this.isSellerPricing ? 1.05 : 1.02;
    return Math.round((salePrice * multiplier + Number.EPSILON) * 100) / 100;
  }

  ngOnChanges(changes: SimpleChanges): void {
    if (changes['editingProduct']) {
      this.variantsArray.clear();
      if (this.editingProduct) {
        this.form.patchValue({
          name: this.editingProduct.name ?? '',
          type: this.editingProduct.type ?? '',
          sport: this.editingProduct.sport ?? '',
          brand: this.editingProduct.brand ?? '',
          basePrice: this.editingProduct.basePrice ?? this.editingProduct.price ?? 0,
          salesChannel: this.adminOnlineOnly ? 'ONLINE' : this.editingProduct.salesChannel ?? 'BOTH',
          imageUrl: this.editingProduct.imageUrl ?? '',
          description: this.editingProduct.description ?? ''
        });
        const list = this.editingProduct.variants ?? [];
        if (list.length > 0) {
          for (const v of list) {
            this.addVariant(v);
          }
        } else {
          this.addVariant();
        }
      } else {
        this.form.reset({
          name: '',
          type: 'EQUIPMENT',
          sport: '',
          brand: '',
          basePrice: 0,
          salesChannel: this.adminOnlineOnly ? 'ONLINE' : 'BOTH',
          imageUrl: '',
          description: ''
        });
        this.addVariant();
      }
    }
  }

  addVariant(variant?: ProductVariant): void {
    const requiresInitialStock = this.allowStockEdit && variant?.id == null;
    this.variantsArray.push(new FormGroup({
      id: new FormControl<number | null>(variant?.id ?? null),
      sku: new FormControl(variant?.sku ?? '', { nonNullable: true }),
      sizeLabel: new FormControl(variant?.sizeLabel ?? '', { nonNullable: true, validators: Validators.required }),
      priceOverride: new FormControl<number | null>(
        this.isSellerPricing ? variant?.priceOverride ?? null : null, [Validators.min(0)]),
      stock: new FormControl(variant?.stock ?? (this.allowStockEdit ? 1 : 0), {
        nonNullable: true,
        validators: [Validators.required, Validators.min(requiresInitialStock ? 1 : 0), Validators.pattern(/^\d+$/)]
      })
    }));
  }

  removeVariant(index: number): void {
    if (this.variantsArray.length > 1) {
      this.variantsArray.removeAt(index);
    }
  }

  submit(): void {
    if (this.imageUploading() || this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }

    const raw = this.form.getRawValue();
    const variants: ProductVariant[] = raw.variants.map(v => ({
      ...(v.id != null ? { id: v.id } : {}),
      sku: v.id != null ? v.sku.trim() : '',
      sizeLabel: v.sizeLabel.trim(),
      priceOverride: this.isSellerPricing && v.priceOverride != null && v.priceOverride !== ('' as unknown)
        ? Number(v.priceOverride) : null,
      stock: this.allowStockEdit ? Number(v.stock) : 0
    }));

    this.productSaved.emit({
      ...(this.editingProduct?.id != null ? { id: this.editingProduct.id } : {}),
      name: raw.name.trim(),
      type: raw.type.trim(),
      sport: raw.sport.trim(),
      brand: raw.brand.trim(),
      basePrice: Number(raw.basePrice),
      salesChannel: this.adminOnlineOnly ? 'ONLINE' : raw.salesChannel,
      imageUrl: raw.imageUrl.trim(),
      description: raw.description.trim(),
      active: true,
      variants
    });
  }

  cancel(): void {
    this.cancelled.emit();
  }
}
