export type OrderPaymentStatus = 'UNPAID' | 'PAID';
export type OrderPaymentMethod = 'COD' | 'TRANSFER';

export interface OnlineOrderRequest {
  requestId: string;
  recipientName: string;
  recipientPhone: string;
  recipientEmail: string;
  shippingAddress: string;
  note: string;
  paymentMethod: OrderPaymentMethod;
  items: { variantId: string; quantity: number }[];
}

export interface Order {
  id: string;
  orderCode: string;
  paymentStatus: OrderPaymentStatus;
  channel: 'ONLINE';
  status: 'PENDING' | 'CONFIRMED' | 'COMPLETED' | 'CANCELLED';
  totalAmount: number;
  paymentMethod: OrderPaymentMethod;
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
  imageUrl?: string | null;
  sizeLabel: string;
  quantity: number;
  unitPrice: number;
  lineTotal: number;
}
