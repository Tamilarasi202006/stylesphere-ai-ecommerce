import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import axios from 'axios';
import api from '../lib/api';
import OrderStatusBadge from '../components/OrderStatusBadge';
import type { ApiError, OrderResponse } from '../types';

export default function OrdersPage() {
  const [orders, setOrders] = useState<OrderResponse[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  useEffect(() => {
    let active = true;
    api
      .get<OrderResponse[]>('/orders')
      .then((res) => {
        if (active) setOrders(res.data);
      })
      .catch((err) => {
        if (!active) return;
        if (axios.isAxiosError<ApiError>(err)) {
          setError(err.response?.data?.message || 'Failed to load your orders.');
        } else {
          setError('Unable to reach the server.');
        }
      })
      .finally(() => {
        if (active) setLoading(false);
      });

    return () => {
      active = false;
    };
  }, []);

  return (
    <section className="max-w-4xl mx-auto px-4 py-10 space-y-6">
      <div className="flex items-center justify-between">
        <h1 className="text-2xl font-bold text-gray-900">
          My Orders <span className="text-gold">•</span>
        </h1>
        <span className="text-sm text-gray-500">
          {orders.length} {orders.length === 1 ? 'order' : 'orders'}
        </span>
      </div>

      {loading && <p className="text-gray-500">Loading orders...</p>}

      {!loading && error && (
        <div
          role="alert"
          className="rounded-lg bg-red-50 border border-red-200 text-red-700 text-sm px-4 py-3"
        >
          {error}
        </div>
      )}

      {!loading && !error && orders.length === 0 && (
        <div className="bg-white rounded-2xl shadow-soft border border-purple-100 p-10 text-center space-y-4">
          <p className="text-lg font-medium text-gray-700">No orders yet</p>
          <Link
            to="/"
            className="inline-block px-6 py-2.5 rounded-xl bg-primary text-white text-sm font-semibold hover:bg-purple-700 transition"
          >
            Browse products
          </Link>
        </div>
      )}

      {!loading && !error && orders.length > 0 && (
        <div className="space-y-4">
          {orders.map((order) => {
            const itemCount = order.items.reduce((sum, i) => sum + i.quantity, 0);
            return (
              <Link
                key={order.id}
                to={`/orders/${order.id}`}
                className="block bg-white rounded-2xl shadow-soft border border-purple-100 p-6 hover:border-primary/50 hover:shadow-md transition"
              >
                <div className="flex flex-wrap items-center justify-between gap-4">
                  <div className="space-y-1">
                    <div className="flex items-center gap-3">
                      <span className="text-lg font-bold text-gray-900">
                        Order #{order.id}
                      </span>
                      <OrderStatusBadge status={order.status} />
                    </div>
                    <p className="text-xs text-gray-500">
                      {new Date(order.createdAt).toLocaleString()} • {itemCount}{' '}
                      {itemCount === 1 ? 'item' : 'items'}
                    </p>
                  </div>
                  <p className="text-xl font-bold text-primary">
                    ₹{Number(order.totalAmount).toFixed(2)}
                  </p>
                </div>
              </Link>
            );
          })}
        </div>
      )}
    </section>
  );
}
