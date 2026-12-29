import { Order } from './order.model';
import { PageResponse } from './page.model';

export interface SellerDailySales {
  date: string;
  posOrderCount: number;
  onlineOrderCount: number;
  posRevenue: number;
  onlineRevenue: number;
}

export interface SellerDashboard {
  handledOrders: number;
  pendingOrders: number;
  confirmedOrders: number;
  completedOrders: number;
  posRevenue: number;
  onlineRevenue: number;
  revenueTrend: SellerDailySales[];
  recentPendingOrders: PageResponse<Order>;
}
