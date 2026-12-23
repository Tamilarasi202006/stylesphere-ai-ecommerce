import { useCallback, useEffect, useState } from 'react';
import { Link, useLocation, useParams } from 'react-router-dom';
import axios from 'axios';
import api, { extractApiErrorMessage } from '../lib/api';
import { formatDateTime } from '../lib/auth';
import { paymentService, type PaymentResponse } from '../services/paymentService';
import OrderStatusBadge from '../components/OrderStatusBadge';
import type { ApiError, OrderResponse, OrderTrackingResponse } from '../types';

interface LocationState {
  order?: OrderResponse;
}

export default function OrderDetailPage() {
  const { id } = useParams<{ id: string }>();
  const location = useLocation();
  const stateOrder = (location.state as LocationState | null)?.order;
  const initialOrder =
    stateOrder && String(stateOrder.id) === String(id) ? stateOrder : null;

  const [order, setOrder] = useState<OrderResponse | null>(initialOrder);
  const [loading, setLoading] = useState(!initialOrder);
  const [notFound, setNotFound] = useState(false);
  const [error, setError] = useState('');
  const [cancelling, setCancelling] = useState(false);

  const [tracking, setTracking] = useState<OrderTrackingResponse | null>(null);
  const [trackingLoading, setTrackingLoading] = useState(true);
  const [trackingError, setTrackingError] = useState('');

  const [payment, setPayment] = useState<PaymentResponse | null>(null);
  const [paying, setPaying] = useState(false);
  const [paymentAlert, setPaymentAlert] = useState<{
    type: 'success' | 'error';
    message: string;
  } | null>(null);

  const loadPayment = useCallback(async () => {
    if (!id) return;
    try {
      const res = await paymentService.getLatestPayment(id);
      setPayment(res);
    } catch (err) {
      if (axios.isAxiosError(err) && err.response?.status === 404) {
        setPayment(null);
      }
    }
  }, [id]);

  const loadTracking = useCallback(async () => {
    if (!id) return;
    setTrackingLoading(true);
    setTrackingError('');
    try {
      const res = await api.get<OrderTrackingResponse>(`/orders/${id}/tracking`);
      setTracking(res.data);
    } catch (err) {
      if (axios.isAxiosError<ApiError>(err)) {
        setTrackingError(err.response?.data?.message || 'Could not load order tracking.');
      } else {
        setTrackingError('Unable to load order tracking.');
      }
    } finally {
      setTrackingLoading(false);
    }
  }, [id]);

  const loadOrder = useCallback(async () => {
    if (!id) return;
    setError('');
    setNotFound(false);
    try {
      const res = await api.get<OrderResponse>(`/orders/${id}`);
      setOrder(res.data);
    } catch (err) {
      if (axios.isAxiosError<ApiError>(err) && err.response?.status === 404) {
        setNotFound(true);
        setOrder(null);
      } else if (axios.isAxiosError<ApiError>(err)) {
        setError(err.response?.data?.message || 'Failed to load order details.');
      } else {
        setError('Unable to reach the server.');
      }
    } finally {
      setLoading(false);
    }
  }, [id]);

  useEffect(() => {
    void loadTracking();
    void loadPayment();
  }, [loadTracking, loadPayment]);

  const handlePay = async (outcome: 'SUCCESS' | 'FAIL') => {
    if (!order || paying) return;
    setPaying(true);
    setPaymentAlert(null);
    try {
      const res = await paymentService.payOrder(order.id, outcome);
      setPayment(res);
      setPaymentAlert({
        type: 'success',
        message: `Payment succeeded! Ref: ${res.transactionRef}`,
      });
      await Promise.all([loadOrder(), loadTracking()]);
    } catch (err) {
      setPaymentAlert({
        type: 'error',
        message: extractApiErrorMessage(err, 'Payment failed. You can retry payment.'),
      });
      await loadPayment();
    } finally {
      setPaying(false);
    }
  };

  useEffect(() => {
    if (initialOrder) {
      setOrder(initialOrder);
      setLoading(false);
      return;
    }
    setLoading(true);
    void loadOrder();
  }, [id, initialOrder, loadOrder]);

  const handleCancelOrder = async () => {
    if (!order || cancelling) return;
    if (!window.confirm('Are you sure you want to cancel this order?')) {
      return;
    }

    setError('');
    setCancelling(true);
    try {
      await api.post(`/orders/${order.id}/cancel`);
      await Promise.all([loadOrder(), loadTracking()]);
    } catch (err) {
      if (axios.isAxiosError<ApiError>(err)) {
        setError(err.response?.data?.message || 'Could not cancel this order.');
      } else {
        setError('Unable to reach the server.');
      }
    } finally {
      setCancelling(false);
    }
  };

  const canCancel = order?.status === 'PLACED' || order?.status === 'CONFIRMED';
  const discount = Number(order?.discountAmount ?? 0);
  const subtotal = Number(order?.subtotalAmount ?? order?.totalAmount ?? 0);

  return (
    <section className="max-w-4xl mx-auto px-4 py-10 space-y-6">
      {loading && <p className="text-gray-500">Loading order...</p>}

      {!loading && notFound && (
        <div className="bg-white rounded-2xl shadow-soft border border-purple-100 p-10 text-center space-y-4">
          <h1 className="text-2xl font-bold text-gray-900">Order not found</h1>
          <p className="text-sm text-gray-500">
            This order does not exist or does not belong to your account.
          </p>
          <div className="flex justify-center gap-3">
            <Link
              to="/orders"
              className="px-5 py-2.5 rounded-xl bg-primary text-white text-sm font-semibold hover:bg-purple-700 transition"
            >
              View my orders
            </Link>
            <Link
              to="/"
              className="px-5 py-2.5 rounded-xl border border-primary text-primary text-sm font-semibold hover:bg-purple-50 transition"
            >
              Continue shopping
            </Link>
          </div>
        </div>
      )}

      {!loading && error && (
        <div
          role="alert"
          className="rounded-lg bg-red-50 border border-red-200 text-red-700 text-sm px-4 py-3"
        >
          {error}
        </div>
      )}

      {!loading && order && (
        <div className="bg-white rounded-2xl shadow-soft border border-purple-100 p-8 space-y-6">
          {order.status === 'PLACED' && (
            <h1 className="text-2xl font-bold text-green-700">
              Order placed successfully
            </h1>
          )}

          <div className="flex flex-wrap items-center justify-between gap-4 border-b border-purple-100 pb-4">
            <div>
              <p className="text-xs uppercase tracking-wider text-gray-500">Order ID</p>
              <p className="text-xl font-bold text-gray-900">#{order.id}</p>
            </div>
            <div className="text-right space-y-1">
              <OrderStatusBadge status={order.status} />
              <p className="text-xs text-gray-500">
                {new Date(order.createdAt).toLocaleString()}
              </p>
            </div>
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-2 gap-4 text-sm">
            <div className="rounded-xl bg-purple-50/60 p-4">
              <p className="text-xs text-gray-500 mb-1">Shipping Address</p>
              <p className="text-gray-800">{order.shippingAddress}</p>
            </div>
            <div className="rounded-xl bg-purple-50/60 p-4">
              <p className="text-xs text-gray-500 mb-1">Payment Method</p>
              <p className="font-semibold text-gray-800">{order.paymentMethod}</p>
            </div>
          </div>

          <div className="space-y-3">
            <h2 className="text-lg font-bold text-gray-900">Items</h2>
            <ul className="divide-y divide-purple-100">
              {order.items.map((item) => (
                <li
                  key={item.productId}
                  className="py-3 flex items-center justify-between gap-4 text-sm"
                >
                  <div>
                    <p className="font-semibold text-gray-900">{item.productName}</p>
                    <p className="text-xs text-gray-500">Qty: {item.quantity}</p>
                  </div>
                  <p className="font-semibold text-gray-900">
                    ₹{Number(item.lineTotal).toFixed(2)}
                  </p>
                </li>
              ))}
            </ul>
          </div>

          <div className="border-t border-purple-100 pt-4 space-y-2 text-sm">
            <div className="flex justify-between text-gray-600">
              <span>Subtotal</span>
              <span>₹{subtotal.toFixed(2)}</span>
            </div>

            {discount > 0 && (
              <div className="flex justify-between text-green-700">
                <span>
                  Discount{order.couponCode ? ` (${order.couponCode})` : ''}
                </span>
                <span>−₹{discount.toFixed(2)}</span>
              </div>
            )}

            <div className="flex justify-between text-base font-bold text-gray-900 pt-2 border-t border-purple-100">
              <span>Total</span>
              <span className="text-primary">
                ₹{Number(order.totalAmount).toFixed(2)}
              </span>
            </div>
          </div>

          <div className="flex flex-wrap items-center gap-3 pt-2">
            <Link
              to="/"
              className="px-6 py-2.5 rounded-xl bg-primary text-white text-sm font-semibold hover:bg-purple-700 transition"
            >
              Continue shopping
            </Link>
            <Link
              to="/orders"
              className="px-6 py-2.5 rounded-xl border border-primary text-primary text-sm font-semibold hover:bg-purple-50 transition"
            >
              View my orders
            </Link>
            {canCancel && (
              <button
                type="button"
                disabled={cancelling}
                onClick={handleCancelOrder}
                className="ml-auto px-5 py-2.5 rounded-xl border border-red-300 text-red-600 text-sm font-semibold hover:bg-red-50 disabled:opacity-50 transition"
              >
                {cancelling ? 'Cancelling...' : 'Cancel order'}
              </button>
            )}
          </div>
        </div>
      )}

      {/* Order Tracking Timeline Card */}
      {!loading && order && (
        <div className="bg-white rounded-2xl shadow-soft border border-purple-100 p-8 space-y-4">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <h2 className="text-xl font-bold text-gray-900">
              Payment <span className="text-gold">•</span>
            </h2>
            {payment && (
              <span
                className={`px-2.5 py-0.5 rounded-full text-xs font-semibold ${
                  payment.status === 'SUCCESS'
                    ? 'bg-green-100 text-green-700'
                    : payment.status === 'FAILED'
                    ? 'bg-red-100 text-red-700'
                    : 'bg-purple-100 text-primary'
                }`}
              >
                {payment.status}
              </span>
            )}
          </div>

          {paymentAlert && (
            <div
              role="alert"
              className={
                paymentAlert.type === 'success'
                  ? 'rounded-lg bg-green-50 border border-green-200 text-green-700 text-sm px-4 py-3'
                  : 'rounded-lg bg-red-50 border border-red-200 text-red-700 text-sm px-4 py-3'
              }
            >
              {paymentAlert.message}
            </div>
          )}

          {payment ? (
            <div className="text-sm text-gray-600 space-y-1">
              <p>
                Amount: <span className="font-semibold text-gray-900">₹{Number(payment.amount).toFixed(2)}</span>
              </p>
              <p>
                Transaction Ref: <span className="font-mono text-gray-800">{payment.transactionRef}</span>
              </p>
              {payment.failureReason && (
                <p className="text-red-600">Reason: {payment.failureReason}</p>
              )}
            </div>
          ) : (
            <p className="text-sm text-gray-500">No payment recorded yet.</p>
          )}

          {order.status === 'PLACED' && (
            <div className="flex flex-wrap gap-3 pt-2">
              <button
                type="button"
                disabled={paying}
                onClick={() => void handlePay('SUCCESS')}
                className="px-5 py-2.5 rounded-xl bg-primary text-white text-sm font-semibold hover:bg-purple-700 disabled:opacity-50 transition"
              >
                {paying
                  ? 'Processing...'
                  : payment?.status === 'FAILED'
                  ? 'Retry Payment (Success)'
                  : 'Pay Now (Success)'}
              </button>
              <button
                type="button"
                disabled={paying}
                onClick={() => void handlePay('FAIL')}
                className="px-5 py-2.5 rounded-xl border border-red-300 text-red-600 text-sm font-semibold hover:bg-red-50 disabled:opacity-50 transition"
              >
                Simulate Failure
              </button>
            </div>
          )}
        </div>
      )}

      {/* Order Tracking Timeline Card */}
      {!loading && order && (
        <div className="bg-white rounded-2xl shadow-soft border border-purple-100 p-8 space-y-5">
          <h2 className="text-xl font-bold text-gray-900">
            Order tracking <span className="text-gold">•</span>
          </h2>

          {trackingLoading && <p className="text-sm text-gray-500">Loading tracking...</p>}

          {!trackingLoading && trackingError && (
            <div
              role="alert"
              className="rounded-lg bg-red-50 border border-red-200 text-red-700 text-sm px-4 py-3"
            >
              {trackingError}
            </div>
          )}

          {!trackingLoading && !trackingError && tracking && tracking.history.length === 0 && (
            <p className="text-sm text-gray-500">No status changes yet.</p>
          )}

          {!trackingLoading && !trackingError && tracking && tracking.history.length > 0 && (
            <ol className="relative border-l-2 border-purple-200 ml-2 space-y-6">
              {tracking.history.map((step, index) => (
                <li key={`${step.toStatus}-${step.changedAt}-${index}`} className="ml-6">
                  <span className="absolute -left-[9px] mt-1 w-4 h-4 rounded-full bg-primary ring-4 ring-purple-100" />
                  <div className="flex flex-wrap items-center gap-2">
                    <OrderStatusBadge status={step.toStatus} />
                    <span className="text-xs text-gray-500">
                      {formatDateTime(step.changedAt)}
                    </span>
                  </div>
                  {step.note && (
                    <p className="text-sm text-gray-600 mt-1">{step.note}</p>
                  )}
                </li>
              ))}
            </ol>
          )}
        </div>
      )}
    </section>
  );
}
