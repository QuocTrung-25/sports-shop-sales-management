import { Component, EventEmitter, Input, OnChanges, OnInit, Output, SimpleChanges, signal } from '@angular/core';
import { FormArray, FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';

import { ProductVariant, SportProduct } from '../../../core/models/sport-product.model';
import { ProductService, SportOption } from '../../../core/services/product.service';

type VariantFormGroup = FormGroup<{
  id: FormControl<number | null>;
  sku: FormControl<string>;
  sizeLabel: FormControl<string>;
  priceOverride: FormControl<number | null>;
  stock: FormControl<number>;
}>;

@Component({
  selector: 'app-product-form',
  standalone: true,
  imports: [ReactiveFormsModule],
  templateUrl: './product-form.component.html'
})
export class ProductFormComponent implements OnChanges, OnInit {

  @Input() editingProduct: SportProduct | null = null;
  @Input() serverError = '';
  @Input() saving = false;
  @Output() readonly productSaved = new EventEmitter<SportProduct>();
  @Output() readonly cancelled = new EventEmitter<void>();

  readonly sports = signal<SportOption[]>([]);
  readonly sportsError = signal('');

  readonly form = new FormGroup({
    name: new FormControl('', { nonNullable: true, validators: Validators.required }),
    type: new FormControl('EQUIPMENT', { nonNullable: true, validators: Validators.required }),
    sport: new FormControl('', { nonNullable: true }),
    brand: new FormControl('', { nonNullable: true }),
    basePrice: new FormControl(0, {
      nonNullable: true,
      validators: [Validators.required, Validators.min(0)]
    }),
    imageUrl: new FormControl('', { nonNullable: true }),
    description: new FormControl('', { nonNullable: true }),
    variants: new FormArray<VariantFormGroup>([])
  });

  constructor(private readonly productService: ProductService) {
    this.addVariant();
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
          imageUrl: '',
          description: ''
        });
        this.addVariant();
      }
    }
  }

  addVariant(variant?: ProductVariant): void {
    this.variantsArray.push(new FormGroup({
      id: new FormControl<number | null>(variant?.id ?? null),
      sku: new FormControl(variant?.sku ?? '', { nonNullable: true }),
      sizeLabel: new FormControl(variant?.sizeLabel ?? '', { nonNullable: true, validators: Validators.required }),
      priceOverride: new FormControl<number | null>(variant?.priceOverride ?? null, [Validators.min(0)]),
      stock: new FormControl(variant?.stock ?? 0, { nonNullable: true, validators: [Validators.required, Validators.min(0)] })
    }));
  }

  removeVariant(index: number): void {
    if (this.variantsArray.length > 1) {
      this.variantsArray.removeAt(index);
    }
  }

  submit(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }

    const raw = this.form.getRawValue();
    const variants: ProductVariant[] = raw.variants.map(v => ({
      ...(v.id != null ? { id: v.id } : {}),
      sku: v.id != null ? v.sku.trim() : '',
      sizeLabel: v.sizeLabel.trim(),
      priceOverride: v.priceOverride != null && v.priceOverride !== ('' as unknown) ? Number(v.priceOverride) : null,
      stock: Number(v.stock)
    }));

    this.productSaved.emit({
      ...(this.editingProduct?.id != null ? { id: this.editingProduct.id } : {}),
      name: raw.name.trim(),
      type: raw.type.trim(),
      sport: raw.sport.trim(),
      brand: raw.brand.trim(),
      basePrice: Number(raw.basePrice),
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
