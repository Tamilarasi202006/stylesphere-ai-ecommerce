import api from '../lib/api';

export interface PaymentResponse {
  id: number;
  orderId: number;
  orderStatus: string;
  amount: number;
  method: string;
  status: 'PENDING' | 'SUCCESS' | 'FAILED' | 'REFUNDED';
  transactionRef: string;
  failureReason?: string | null;
  createdAt: string;
}

export const paymentService = {
  async getLatestPayment(orderId: number | string): Promise<PaymentResponse> {
    const res = await api.get<PaymentResponse>(`/orders/${orderId}/payment`);
    return res.data;
  },

  async payOrder(
    orderId: number | string,
    simulatedOutcome: 'SUCCESS' | 'FAIL'
  ): Promise<PaymentResponse> {
    const res = await api.post<PaymentResponse>(`/orders/${orderId}/pay`, {
      simulatedOutcome,
    });
    return res.data;
  },
};
