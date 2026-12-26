export type OrderChannel = 'POS' | 'ONLINE';
export type OrderStatus = 'PENDING' | 'CONFIRMED' | 'COMPLETED' | 'CANCELLED';
export type PaymentMethod = 'CASH' | 'TRANSFER' | 'COD';

export interface OrderItem {
  variantId: number;
  productName: string;
  sizeLabel: string;
  quantity: number;
  unitPrice: number;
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
  shippingAddress?: string | null;
  note?: string | null;
  paymentMethod: PaymentMethod;
  status: OrderStatus;
  subtotalAmount: number;
  discountAmount: number;
  totalAmount: number;
  createdAt: string;
  updatedAt: string;
  items: OrderItem[];
}

export type OrderPaymentMethod = 'COD' | 'TRANSFER';
export type OnlineOrder = Omit<Order, 'paymentMethod'> & { paymentMethod: OrderPaymentMethod };

export interface OnlineOrderRequest {
  requestId: string;
  recipientName: string;
  recipientPhone: string;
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
