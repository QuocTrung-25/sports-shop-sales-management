import { Component, OnInit, computed, signal } from '@angular/core';
import { CurrencyPipe } from '@angular/common';
import { RouterLink } from '@angular/router';
import { forkJoin } from 'rxjs';
import { Order } from '../../core/models/order.model';
import { SportProduct } from '../../core/models/sport-product.model';
import { AuthService } from '../../core/services/auth.service';
import { OrderService } from '../../core/services/order.service';
import { ProductService } from '../../core/services/product.service';

@Component({
  selector: 'app-seller-dashboard',
  standalone: true,
  imports: [CurrencyPipe, RouterLink],
  templateUrl: './seller-dashboard.component.html'
})
export class SellerDashboardComponent implements OnInit {
  readonly orders = signal<Order[]>([]);
  readonly salesOrders = signal<Order[]>([]);
  readonly sellerProducts = signal<SportProduct[]>([]);
  readonly loading = signal(true);
  readonly error = signal('');
  readonly chartLoading = signal(true);
  readonly chartError = signal('');
  readonly chartPeriod = signal<'MONTH' | 'YEAR'>('MONTH');
  readonly pendingCount = computed(() => this.orders().filter(order => order.status === 'PENDING').length);
  readonly confirmedCount = computed(() => this.orders().filter(order => order.status === 'CONFIRMED').length);
  readonly pendingOrders = computed(() => this.orders().filter(order => order.status === 'PENDING').slice(0, 5));
  readonly basePriceByVariantId = computed(() => {
    const prices = new Map<number, number>();
    for (const product of this.sellerProducts()) {
      for (const variant of product.variants ?? []) {
        if (variant.id != null && product.basePrice != null) {
          prices.set(variant.id, product.basePrice);
        }
      }
    }
    return prices;
  });
  readonly legacyCostCount = computed(() => {
    const basePrices = this.basePriceByVariantId();
    return this.salesOrders().reduce((count, order) =>
      count + order.items.filter(item => item.basePriceSnapshot == null
        && basePrices.has(item.variantId)).length, 0);
  });
  readonly missingCostCount = computed(() => {
    const basePrices = this.basePriceByVariantId();
    return this.salesOrders().reduce((count, order) =>
      count + order.items.filter(item => item.basePriceSnapshot == null
        && !basePrices.has(item.variantId)).length, 0);
  });
  readonly chartBars = computed(() => {
    const period = this.chartPeriod();
    const today = new Date();
    const year = today.getFullYear();
    const month = today.getMonth();
    const buckets = period === 'MONTH'
      ? [
          { label: '1–10', from: `${year}-${this.pad(month + 1)}-01`, to: `${year}-${this.pad(month + 1)}-10` },
          { label: '11–20', from: `${year}-${this.pad(month + 1)}-11`, to: `${year}-${this.pad(month + 1)}-20` },
          { label: `21–${new Date(year, month + 1, 0).getDate()}`, from: `${year}-${this.pad(month + 1)}-21`, to: this.localDate(new Date(year, month + 1, 0)) }
        ]
      : Array.from({ length: 12 }, (_, index) => ({
          label: `T${index + 1}`,
          from: `${year}-${this.pad(index + 1)}-01`,
          to: this.localDate(new Date(year, index + 1, 0))
        }));
    const orders = this.salesOrders();
    const basePrices = this.basePriceByVariantId();
    const rows = buckets.map(bucket => {
      const completed = orders.filter(order => {
        const orderDate = order.createdAt.slice(0, 10);
        return order.status === 'COMPLETED' && orderDate >= bucket.from && orderDate <= bucket.to;
      });
      const onlineGross = completed.filter(order => order.channel === 'ONLINE')
        .reduce((sum, order) => sum + order.totalAmount, 0);
      const posGross = completed.filter(order => order.channel === 'POS')
        .reduce((sum, order) => sum + order.totalAmount, 0);
      const cost = completed.reduce((sum, order) => sum + order.items.reduce((lineSum, item) =>
        lineSum + (item.basePriceSnapshot ?? basePrices.get(item.variantId) ?? 0) * item.quantity, 0), 0);
      const fee = this.roundPrice(onlineGross * 0.05);
      const netRevenue = onlineGross + posGross - fee;
      return { ...bucket, cost, onlineGross, posGross, fee, netRevenue, profit: netRevenue - cost };
    });
    const maximum = Math.max(1, ...rows.flatMap(row =>
      [row.cost, row.onlineGross, row.posGross, row.fee, row.netRevenue, row.profit].map(Math.abs)));
    const groupWidth = 900 / rows.length;
    const barWidth = Math.min(10, groupWidth * 0.14);
    const baseline = 220;
    const scale = 170 / maximum;
    const colors = ['#64748b', '#22c55e', '#f97316', '#ef4444', '#2563eb', '#8b5cf6'];

    return rows.map((row, index) => {
      const center = groupWidth * (index + 0.5);
      const values = [row.cost, row.onlineGross, row.posGross, row.fee, row.netRevenue, row.profit];
      return {
        ...row,
        bars: values.map((value, series) => {
          const height = value === 0 ? 0 : Math.max(3, Math.abs(value) * scale);
          return {
            x: center + (series - (values.length - 1) / 2) * (barWidth + 2),
            y: baseline - height,
            height,
            value,
            color: value < 0 ? '#b91c1c' : colors[series],
            label: ['Giá nhập cơ bản', 'Bán online', 'Bán tại quầy', 'Phí sàn 5%', 'Seller nhận', 'Lãi ước tính'][series]
          };
        }),
        labelX: center
      };
    });
  });
  readonly chartTotals = computed(() => this.chartBars().reduce((total, row) => ({
    cost: total.cost + row.cost,
    onlineGross: total.onlineGross + row.onlineGross,
    posGross: total.posGross + row.posGross,
    fee: total.fee + row.fee,
    netRevenue: total.netRevenue + row.netRevenue,
    profit: total.profit + row.profit
  }), { cost: 0, onlineGross: 0, posGross: 0, fee: 0, netRevenue: 0, profit: 0 }));

  constructor(
    private readonly orderService: OrderService,
    private readonly productService: ProductService,
    private readonly auth: AuthService
  ) {}

  get username(): string {
    return this.auth.getUsername() || 'Nhân viên';
  }

  ngOnInit(): void {
    this.load();
  }

  load(): void {
    this.loading.set(true);
    this.orderService.searchSeller({ channel: 'ONLINE' }).subscribe({
      next: orders => {
        this.orders.set(orders);
        this.loading.set(false);
      },
      error: err => {
        this.error.set(err?.error?.message || 'Không thể tải tổng quan đơn hàng.');
        this.loading.set(false);
      }
    });
    this.loadSalesChart();
  }

  selectChartPeriod(period: 'MONTH' | 'YEAR'): void {
    if (this.chartPeriod() === period) return;
    this.chartPeriod.set(period);
    this.loadSalesChart();
  }

  loadSalesChart(): void {
    const now = new Date();
    const from = this.chartPeriod() === 'MONTH'
      ? `${now.getFullYear()}-${this.pad(now.getMonth() + 1)}-01`
      : `${now.getFullYear()}-01-01`;
    const to = this.chartPeriod() === 'MONTH'
      ? this.localDate(new Date(now.getFullYear(), now.getMonth() + 1, 0))
      : `${now.getFullYear()}-12-31`;
    this.chartLoading.set(true);
    this.chartError.set('');
    forkJoin({
      orders: this.orderService.searchSellerHistory({ from, to, status: 'COMPLETED' }),
      products: this.productService.getSellerProducts()
    }).subscribe({
      next: ({ orders, products }) => {
        this.salesOrders.set(orders);
        this.sellerProducts.set(products);
        this.chartLoading.set(false);
      },
      error: err => {
        this.chartError.set(err?.error?.detail || err?.error?.message || 'Không thể tải thống kê doanh thu seller.');
        this.chartLoading.set(false);
      }
    });
  }

  private pad(value: number): string {
    return String(value).padStart(2, '0');
  }

  private localDate(date: Date): string {
    return `${date.getFullYear()}-${this.pad(date.getMonth() + 1)}-${this.pad(date.getDate())}`;
  }

  private roundPrice(value: number): number {
    return Math.round((value + Number.EPSILON) * 100) / 100;
  }
}
