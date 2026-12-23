import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { extractApiErrorMessage } from '../lib/api';
import { wishlistService, type WishlistItem } from '../services/wishlistService';

export default function WishlistPage() {
  const [items, setItems] = useState<WishlistItem[]>([]);
  const [loading, setLoading] = useState(true);
  const [busyId, setBusyId] = useState<number | null>(null);
  const [alert, setAlert] = useState<{ type: 'success' | 'error'; message: string } | null>(null);

  const loadWishlist = useCallback(async () => {
    try {
      const data = await wishlistService.getWishlist();
      setItems(data);
    } catch (err) {
      setAlert({
        type: 'error',
        message: extractApiErrorMessage(err, 'Failed to load your wishlist.'),
      });
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void loadWishlist();
  }, [loadWishlist]);

  const handleRemove = async (productId: number) => {
    setBusyId(productId);
    setAlert(null);
    try {
      await wishlistService.removeItem(productId);
      setAlert({ type: 'success', message: 'Removed from wishlist.' });
      await loadWishlist();
    } catch (err) {
      setAlert({
        type: 'error',
        message: extractApiErrorMessage(err, 'Could not remove item from wishlist.'),
      });
    } finally {
      setBusyId(null);
    }
  };

  const handleMoveToCart = async (productId: number) => {
    setBusyId(productId);
    setAlert(null);
    try {
      await wishlistService.moveToCart(productId);
      setAlert({ type: 'success', message: 'Moved item to your cart!' });
      await loadWishlist();
    } catch (err) {
      setAlert({
        type: 'error',
        message: extractApiErrorMessage(err, 'Could not move item to cart.'),
      });
    } finally {
      setBusyId(null);
    }
  };

  return (
    <section className="max-w-5xl mx-auto px-4 py-10 space-y-6">
      <div className="flex items-center justify-between">
        <h1 className="text-2xl font-bold text-gray-900">
          Your Wishlist <span className="text-gold">•</span>
        </h1>
        <span className="text-sm text-gray-500">
          {items.length} {items.length === 1 ? 'item' : 'items'}
        </span>
      </div>

      {alert && (
        <div
          role="alert"
          className={
            alert.type === 'success'
              ? 'rounded-lg bg-green-50 border border-green-200 text-green-700 text-sm px-4 py-3'
              : 'rounded-lg bg-red-50 border border-red-200 text-red-700 text-sm px-4 py-3'
          }
        >
          {alert.message}
        </div>
      )}

      {loading && <p className="text-gray-500">Loading wishlist...</p>}

      {!loading && items.length === 0 && (
        <div className="bg-white rounded-2xl shadow-soft border border-purple-100 p-10 text-center space-y-4">
          <p className="text-lg font-medium text-gray-700">Your wishlist is empty</p>
          <Link
            to="/"
            className="inline-block px-6 py-2.5 rounded-xl bg-primary text-white text-sm font-semibold hover:bg-purple-700 transition"
          >
            Browse products
          </Link>
        </div>
      )}

      {!loading && items.length > 0 && (
        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-6">
          {items.map((item) => {
            const busy = busyId === item.productId;
            return (
              <div
                key={item.productId}
                className="bg-white rounded-2xl shadow-soft border border-purple-100 p-6 flex flex-col justify-between gap-4"
              >
                <div className="space-y-1">
                  <Link
                    to={`/products/${item.productId}`}
                    className="text-base font-semibold text-gray-900 hover:text-primary transition"
                  >
                    {item.name}
                  </Link>
                  <div className="flex items-baseline gap-2">
                    <span className="text-lg font-bold text-primary">
                      ₹{Number(item.finalPrice).toFixed(2)}
                    </span>
                    {Number(item.discount) > 0 && (
                      <span className="text-xs text-gray-400 line-through">
                        ₹{Number(item.price).toFixed(2)}
                      </span>
                    )}
                  </div>
                </div>

                <div className="flex gap-2">
                  <button
                    type="button"
                    disabled={busy}
                    onClick={() => void handleMoveToCart(item.productId)}
                    className="flex-1 py-2 rounded-lg bg-primary text-white text-xs font-semibold hover:bg-purple-700 disabled:opacity-50 transition"
                  >
                    Move to Cart
                  </button>
                  <button
                    type="button"
                    disabled={busy}
                    onClick={() => void handleRemove(item.productId)}
                    className="px-3 py-2 rounded-lg border border-red-200 text-red-600 text-xs font-semibold hover:bg-red-50 disabled:opacity-50 transition"
                  >
                    Remove
                  </button>
                </div>
              </div>
            );
          })}
        </div>
      )}
    </section>
  );
}
