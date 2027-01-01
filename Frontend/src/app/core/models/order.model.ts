export type OrderChannel = 'POS' | 'ONLINE';
export type OrderStatus = 'PENDING' | 'CONFIRMED' | 'COMPLETED' | 'CANCELLED';
export type PaymentMethod = 'CASH' | 'TRANSFER' | 'COD';

export interface OrderItem {
  variantId: number;
  productName: string;
  sku?: string | null;
  sizeLabel: string;
  quantity: number;
  unitPrice: number;
  basePriceSnapshot?: number | null;
  lineTotal: number;
}

export interface Order {
  id: number;
  orderCode: string;
  channel: OrderChannel;
  customerId: number | null;
  sellerId: number | null;
  recipientName: string;
  recipientPhone: string;
  recipientEmail?: string | null;
  shippingAddress?: string | null;
  note?: string | null;
  paymentMethod: PaymentMethod;
  paymentStatus: OrderPaymentStatus;
  status: OrderStatus;
  subtotalAmount: number;
  discountAmount: number;
  totalAmount: number;
  createdAt: string;
  updatedAt: string;
  items: OrderItem[];
}

export type OrderPaymentStatus = 'UNPAID' | 'PAID';
export type OrderPaymentMethod = 'COD' | 'TRANSFER';
export type OnlineOrder = Omit<Order, 'paymentMethod'> & { paymentMethod: OrderPaymentMethod };

export interface OnlineOrderRequest {
  requestId: string;
  recipientName: string;
  recipientPhone: string;
  recipientEmail: string;
  shippingAddress: string;
  note: string;
  paymentMethod: OrderPaymentMethod;
  items: { variantId: number; quantity: number }[];
}

export interface PosOrderItemRequest {
  variantId: number;
  quantity: number;
}

export interface PosOrderRequest {
  customerId: number | null;
  items: PosOrderItemRequest[];
  discountAmount: number;
  paymentMethod: Exclude<PaymentMethod, 'COD'>;
  paymentConfirmed: boolean;
}

export interface OrderFilters {
  channel?: OrderChannel;
  status?: OrderStatus | '';
  customerId?: number;
  from?: string;
  to?: string;
  q?: string;
}

export interface CustomerOrder extends Pick<Order, 'id' | 'orderCode' | 'status' | 'totalAmount' | 'paymentStatus'> {
  createdAt: string;
  paymentMethod: OrderPaymentMethod;
  items?: CustomerOrderLine[];
}

export interface CustomerOrderDetail extends CustomerOrder {
  recipientName: string;
  recipientPhone: string;
  recipientEmail?: string | null;
  shippingAddress?: string | null;
  note?: string | null;
  items: CustomerOrderLine[];
}

export interface CustomerOrderLine {
  variantId: Order['id'];
  productName: string;
  sku?: string | null;
  imageUrl?: string | null;
  sizeLabel: string;
  quantity: number;
  unitPrice: number;
  lineTotal: number;
}
