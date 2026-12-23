import { useEffect, useState } from 'react';
import axios from 'axios';
import api from '../lib/api';
import { formatDateTime } from '../lib/auth';
import OrderStatusBadge from '../components/OrderStatusBadge';
import type {
  AnalyticsSummaryResponse,
  ApiError,
  OrderResponse,
  OrderStatusSummaryResponse,
  TopProductResponse,
} from '../types';

function extractError(err: unknown, fallback: string): string {
  if (axios.isAxiosError<ApiError>(err)) {
    return err.response?.data?.message || fallback;
  }
  return 'Unable to reach the server.';
}

export default function AdminPage() {
  const [summary, setSummary] = useState<AnalyticsSummaryResponse | null>(null);
  const [summaryLoading, setSummaryLoading] = useState(true);
  const [summaryError, setSummaryError] = useState('');

  const [statusSummary, setStatusSummary] = useState<OrderStatusSummaryResponse | null>(null);
  const [statusLoading, setStatusLoading] = useState(true);
  const [statusError, setStatusError] = useState('');

  const [topProducts, setTopProducts] = useState<TopProductResponse[]>([]);
  const [topLoading, setTopLoading] = useState(true);
  const [topError, setTopError] = useState('');

  const [orders, setOrders] = useState<OrderResponse[]>([]);
  const [ordersLoading, setOrdersLoading] = useState(true);
  const [ordersError, setOrdersError] = useState('');

  useEffect(() => {
    let active = true;

    api
      .get<AnalyticsSummaryResponse>('/admin/analytics/summary')
      .then((res) => {
        if (active) setSummary(res.data);
      })
      .catch((err) => {
        if (active) setSummaryError(extractError(err, 'Failed to load analytics summary.'));
      })
      .finally(() => {
        if (active) setSummaryLoading(false);
      });

    api
      .get<OrderStatusSummaryResponse>('/admin/analytics/orders/status-summary')
      .then((res) => {
        if (active) setStatusSummary(res.data);
      })
      .catch((err) => {
        if (active) setStatusError(extractError(err, 'Failed to load status summary.'));
      })
      .finally(() => {
        if (active) setStatusLoading(false);
      });

    api
      .get<TopProductResponse[]>('/admin/analytics/products/top', { params: { limit: 10 } })
      .then((res) => {
        if (active) setTopProducts(res.data);
      })
      .catch((err) => {
        if (active) setTopError(extractError(err, 'Failed to load top products.'));
      })
      .finally(() => {
        if (active) setTopLoading(false);
      });

    api
      .get<OrderResponse[] | { value: OrderResponse[] }>('/admin/orders')
      .then((res) => {
        if (!active) return;
        const list = Array.isArray(res.data) ? res.data : res.data?.value ?? [];
        setOrders(list);
      })
      .catch((err) => {
        if (active) setOrdersError(extractError(err, 'Failed to load recent orders.'));
      })
      .finally(() => {
        if (active) setOrdersLoading(false);
      });

    return () => {
      active = false;
    };
  }, []);

  return (
    <section className="max-w-6xl mx-auto px-4 py-10 space-y-8">
      <div className="flex items-center justify-between">
        <h1 className="text-2xl font-bold text-gray-900">
          Admin Dashboard <span className="text-gold">•</span>
        </h1>
      </div>

      {/* Summary Cards */}
      <div className="bg-white rounded-2xl shadow-soft border border-purple-100 p-6">
        <h2 className="text-lg font-bold text-gray-900 mb-4">Overview</h2>
        {summaryLoading && <p className="text-sm text-gray-500">Loading summary...</p>}
        {!summaryLoading && summaryError && (
          <p className="text-sm text-red-600">{summaryError}</p>
        )}
        {!summaryLoading && !summaryError && summary && (
          <div className="grid grid-cols-2 lg:grid-cols-4 gap-4">
            <div className="rounded-xl bg-purple-50/70 p-4">
              <p className="text-xs text-gray-500">Total Orders</p>
              <p className="text-2xl font-bold text-gray-900 mt-1">{summary.totalOrders}</p>
            </div>
            <div className="rounded-xl bg-purple-50/70 p-4">
              <p className="text-xs text-gray-500">Total Revenue</p>
              <p className="text-2xl font-bold text-primary mt-1">
                ₹{Number(summary.totalRevenue).toFixed(2)}
              </p>
            </div>
            <div className="rounded-xl bg-purple-50/70 p-4">
              <p className="text-xs text-gray-500">Total Customers</p>
              <p className="text-2xl font-bold text-gray-900 mt-1">{summary.totalCustomers}</p>
            </div>
            <div className="rounded-xl bg-purple-50/70 p-4">
              <p className="text-xs text-gray-500">Total Products</p>
              <p className="text-2xl font-bold text-gray-900 mt-1">{summary.totalProducts}</p>
            </div>
          </div>
        )}
      </div>

      {/* Order Status Summary */}
      <div className="bg-white rounded-2xl shadow-soft border border-purple-100 p-6">
        <h2 className="text-lg font-bold text-gray-900 mb-4">Orders by Status</h2>
        {statusLoading && <p className="text-sm text-gray-500">Loading status counts...</p>}
        {!statusLoading && statusError && (
          <p className="text-sm text-red-600">{statusError}</p>
        )}
        {!statusLoading && !statusError && statusSummary && (
          <div className="grid grid-cols-2 sm:grid-cols-5 gap-4">
            {(
              [
                ['PLACED', statusSummary.placed],
                ['CONFIRMED', statusSummary.confirmed],
                ['SHIPPED', statusSummary.shipped],
                ['DELIVERED', statusSummary.delivered],
                ['CANCELLED', statusSummary.cancelled],
              ] as const
            ).map(([label, count]) => (
              <div
                key={label}
                className="rounded-xl border border-purple-100 p-4 flex flex-col items-center gap-2"
              >
                <OrderStatusBadge status={label} />
                <span className="text-2xl font-bold text-gray-900">{count}</span>
              </div>
            ))}
          </div>
        )}
      </div>

      {/* Top Products Table */}
      <div className="bg-white rounded-2xl shadow-soft border border-purple-100 p-6">
        <h2 className="text-lg font-bold text-gray-900 mb-4">Top Products</h2>
        {topLoading && <p className="text-sm text-gray-500">Loading top products...</p>}
        {!topLoading && topError && <p className="text-sm text-red-600">{topError}</p>}
        {!topLoading && !topError && topProducts.length === 0 && (
          <p className="text-sm text-gray-500">No sales data yet.</p>
        )}
        {!topLoading && !topError && topProducts.length > 0 && (
          <div className="overflow-x-auto">
            <table className="w-full text-sm text-left">
              <thead className="border-b border-purple-100 text-xs uppercase text-gray-500">
                <tr>
                  <th className="py-2 pr-4">Product</th>
                  <th className="py-2 pr-4 text-right">Quantity Sold</th>
                  <th className="py-2 text-right">Revenue</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-purple-50">
                {topProducts.map((p) => (
                  <tr key={p.productId}>
                    <td className="py-3 pr-4 font-medium text-gray-900">{p.productName}</td>
                    <td className="py-3 pr-4 text-right text-gray-700">{p.quantitySold}</td>
                    <td className="py-3 text-right font-semibold text-primary">
                      ₹{Number(p.revenue).toFixed(2)}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>

      {/* Recent Orders */}
      <div className="bg-white rounded-2xl shadow-soft border border-purple-100 p-6">
        <h2 className="text-lg font-bold text-gray-900 mb-4">Recent Orders</h2>
        {ordersLoading && <p className="text-sm text-gray-500">Loading orders...</p>}
        {!ordersLoading && ordersError && (
          <p className="text-sm text-red-600">{ordersError}</p>
        )}
        {!ordersLoading && !ordersError && orders.length === 0 && (
          <p className="text-sm text-gray-500">No orders yet.</p>
        )}
        {!ordersLoading && !ordersError && orders.length > 0 && (
          <div className="overflow-x-auto">
            <table className="w-full text-sm text-left">
              <thead className="border-b border-purple-100 text-xs uppercase text-gray-500">
                <tr>
                  <th className="py-2 pr-4">Order ID</th>
                  <th className="py-2 pr-4">Status</th>
                  <th className="py-2 pr-4">Coupon</th>
                  <th className="py-2 pr-4">Date</th>
                  <th className="py-2 text-right">Total</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-purple-50">
                {orders.map((order) => (
                  <tr key={order.id}>
                    <td className="py-3 pr-4 font-semibold text-gray-900">#{order.id}</td>
                    <td className="py-3 pr-4">
                      <OrderStatusBadge status={order.status} />
                    </td>
                    <td className="py-3 pr-4 text-gray-600">{order.couponCode || '—'}</td>
                    <td className="py-3 pr-4 text-gray-500">
                      {formatDateTime(order.createdAt)}
                    </td>
                    <td className="py-3 text-right font-semibold text-primary">
                      ₹{Number(order.totalAmount).toFixed(2)}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>
    </section>
  );
}
