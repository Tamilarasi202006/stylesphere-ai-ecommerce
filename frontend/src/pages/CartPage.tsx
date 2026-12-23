import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import axios from 'axios';
import api from '../lib/api';
import type { ApiError, CartResponse } from '../types';

export default function CartPage() {
  const [cart, setCart] = useState<CartResponse | null>(null);
  const [loading, setLoading] = useState(true);
  const [busyProductId, setBusyProductId] = useState<number | null>(null);
  const [clearing, setClearing] = useState(false);
  const [error, setError] = useState('');

  const loadCart = useCallback(async () => {
    try {
      const response = await api.get<CartResponse>('/cart');
      setCart(response.data);
    } catch (err) {
      if (axios.isAxiosError<ApiError>(err)) {
        setError(err.response?.data?.message || 'Failed to load your cart.');
      } else {
        setError('Unable to reach the server.');
      }
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void loadCart();
  }, [loadCart]);

  const extractError = (err: unknown, fallback: string) => {
    if (axios.isAxiosError<ApiError>(err)) {
      return err.response?.data?.message || fallback;
    }
    return 'Unable to reach the server.';
  };

  const handleUpdateQuantity = async (productId: number, newQuantity: number) => {
    if (newQuantity < 1 || newQuantity > 10) return;
    setError('');
    setBusyProductId(productId);
    try {
      await api.put(`/cart/items/${productId}`, { quantity: newQuantity });
      await loadCart();
    } catch (err) {
      setError(extractError(err, 'Could not update item quantity.'));
    } finally {
      setBusyProductId(null);
    }
  };

  const handleRemoveItem = async (productId: number) => {
    setError('');
    setBusyProductId(productId);
    try {
      await api.delete(`/cart/items/${productId}`);
      await loadCart();
    } catch (err) {
      setError(extractError(err, 'Could not remove item from cart.'));
    } finally {
      setBusyProductId(null);
    }
  };

  const handleClearCart = async () => {
    if (!window.confirm('Are you sure you want to clear your entire cart?')) {
      return;
    }
    setError('');
    setClearing(true);
    try {
      await api.delete('/cart');
      await loadCart();
    } catch (err) {
      setError(extractError(err, 'Could not clear cart.'));
    } finally {
      setClearing(false);
    }
  };

  return (
    <section className="max-w-5xl mx-auto px-4 py-10 space-y-6">
      <div className="flex items-center justify-between gap-4">
        <h1 className="text-2xl font-bold text-gray-900">
          Your Cart <span className="text-gold">•</span>
        </h1>
        {cart && cart.items.length > 0 && (
          <button
            type="button"
            disabled={clearing}
            onClick={handleClearCart}
            className="text-sm font-medium text-red-600 hover:underline disabled:opacity-50"
          >
            {clearing ? 'Clearing...' : 'Clear cart'}
          </button>
        )}
      </div>

      {error && (
        <div
          role="alert"
          className="rounded-lg bg-red-50 border border-red-200 text-red-700 text-sm px-4 py-3"
        >
          {error}
        </div>
      )}

      {loading && <p className="text-gray-500">Loading cart...</p>}

      {!loading && cart && cart.items.length === 0 && (
        <div className="bg-white rounded-2xl shadow-soft border border-purple-100 p-10 text-center space-y-4">
          <p className="text-lg font-medium text-gray-700">Your cart is empty</p>
          <Link
            to="/"
            className="inline-block px-6 py-2.5 rounded-xl bg-primary text-white text-sm font-semibold hover:bg-purple-700 transition"
          >
            Browse products
          </Link>
        </div>
      )}

      {!loading && cart && cart.items.length > 0 && (
        <div className="grid grid-cols-1 lg:grid-cols-3 gap-6 items-start">
          {/* Items List */}
          <div className="lg:col-span-2 space-y-4">
            {cart.items.map((item) => {
              const isBusy = busyProductId === item.productId || clearing;
              const discount = Number(item.discount ?? 0);

              return (
                <div
                  key={item.productId}
                  className="bg-white rounded-2xl shadow-soft border border-purple-100 p-5 flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4"
                >
                  <div className="space-y-1">
                    <Link
                      to={`/products/${item.productId}`}
                      className="text-base font-semibold text-gray-900 hover:text-primary transition"
                    >
                      {item.productName}
                    </Link>
                    <div className="flex items-center gap-2 text-sm text-gray-600">
                      <span>₹{Number(item.price).toFixed(2)}</span>
                      {discount > 0 && (
                        <span className="px-2 py-0.5 rounded-full bg-gold/15 text-amber-800 text-xs font-semibold">
                          {discount}% OFF
                        </span>
                      )}
                    </div>
                  </div>

                  <div className="flex items-center justify-between sm:justify-end gap-4">
                    {/* Quantity Controls */}
                    <div className="inline-flex items-center rounded-lg border border-purple-200 overflow-hidden">
                      <button
                        type="button"
                        aria-label={`Decrease quantity of ${item.productName}`}
                        disabled={isBusy || item.quantity <= 1}
                        onClick={() => handleUpdateQuantity(item.productId, item.quantity - 1)}
                        className="px-3 py-1.5 text-sm font-bold text-primary hover:bg-purple-50 disabled:text-gray-300 disabled:hover:bg-white disabled:cursor-not-allowed"
                      >
                        −
                      </button>
                      <span className="px-3 py-1.5 text-sm font-semibold text-gray-900 min-w-[2.25rem] text-center">
                        {item.quantity}
                      </span>
                      <button
                        type="button"
                        aria-label={`Increase quantity of ${item.productName}`}
                        disabled={isBusy || item.quantity >= 10}
                        onClick={() => handleUpdateQuantity(item.productId, item.quantity + 1)}
                        className="px-3 py-1.5 text-sm font-bold text-primary hover:bg-purple-50 disabled:text-gray-300 disabled:hover:bg-white disabled:cursor-not-allowed"
                      >
                        +
                      </button>
                    </div>

                    <p className="text-base font-bold text-primary min-w-[5.5rem] text-right">
                      ₹{Number(item.lineTotal).toFixed(2)}
                    </p>

                    <button
                      type="button"
                      disabled={isBusy}
                      onClick={() => handleRemoveItem(item.productId)}
                      className="text-xs font-medium text-red-600 hover:underline disabled:opacity-50"
                    >
                      Remove
                    </button>
                  </div>
                </div>
              );
            })}
          </div>

          {/* Summary Card */}
          <div className="bg-white rounded-2xl shadow-soft border border-purple-100 p-6 space-y-4">
            <h2 className="text-lg font-bold text-gray-900">Order Summary</h2>
            <div className="flex justify-between text-sm text-gray-600">
              <span>Items ({cart.itemCount})</span>
              <span>₹{Number(cart.cartTotal).toFixed(2)}</span>
            </div>
            <div className="border-t border-purple-100 pt-3 flex justify-between text-base font-bold text-gray-900">
              <span>Total</span>
              <span className="text-primary">₹{Number(cart.cartTotal).toFixed(2)}</span>
            </div>
            <Link
              to="/checkout"
              className="block w-full text-center py-3 rounded-xl bg-primary text-white font-semibold hover:bg-purple-700 transition"
            >
              Proceed to checkout
            </Link>
          </div>
        </div>
      )}
    </section>
  );
}
