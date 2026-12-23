import { useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import axios from 'axios';
import api, { extractApiErrorMessage } from '../lib/api';
import { aiService } from '../services/aiService';
import { wishlistService } from '../services/wishlistService';
import AiProductGrid, { type AiDisplayCard } from '../components/ai/AiProductGrid';
import type { ApiError, Product, ProductReviewsResponse } from '../types';

function renderStars(rating: number) {
  const full = Math.max(0, Math.min(5, Math.round(rating)));
  return '★'.repeat(full) + '☆'.repeat(5 - full);
}

export default function ProductDetailsPage() {
  const { id } = useParams<{ id: string }>();

  const [product, setProduct] = useState<Product | null>(null);
  const [productLoading, setProductLoading] = useState(true);
  const [productError, setProductError] = useState('');

  const [reviewsData, setReviewsData] = useState<ProductReviewsResponse | null>(null);
  const [reviewsLoading, setReviewsLoading] = useState(true);
  const [reviewsError, setReviewsError] = useState('');

  const [adding, setAdding] = useState(false);
  const [wishlisting, setWishlisting] = useState(false);
  const [cartAlert, setCartAlert] = useState<{
    type: 'success' | 'error';
    message: string;
  } | null>(null);

  const handleSaveToWishlist = async () => {
    if (!product || wishlisting) return;
    setWishlisting(true);
    setCartAlert(null);
    try {
      await wishlistService.addItem(product.id);
      setCartAlert({ type: 'success', message: 'Saved to your wishlist!' });
    } catch (err) {
      setCartAlert({
        type: 'error',
        message: extractApiErrorMessage(err, 'Could not save item to wishlist.'),
      });
    } finally {
      setWishlisting(false);
    }
  };

  const [aiTitle, setAiTitle] = useState('');
  const [aiCards, setAiCards] = useState<AiDisplayCard[]>([]);
  const [aiLoading, setAiLoading] = useState(false);
  const [aiError, setAiError] = useState('');

  const handleLoadOutfit = async () => {
    if (!product) return;
    setAiLoading(true);
    setAiError('');
    setAiTitle('AI Outfit Recommendations');
    setAiCards([]);
    try {
      const res = await aiService.recommendOutfit({ productId: product.id });
      setAiCards(
        res.slots.map((s) => ({
          product: s.product,
          badge: `${s.slot} (Score ${s.score})`,
        }))
      );
    } catch (err) {
      setAiError(extractApiErrorMessage(err, 'AI service is currently unavailable.'));
    } finally {
      setAiLoading(false);
    }
  };

  const handleLoadAlternatives = async () => {
    if (!product) return;
    setAiLoading(true);
    setAiError('');
    setAiTitle('Brand Alternatives');
    setAiCards([]);
    try {
      const res = await aiService.recommendAlternatives({ productId: product.id, maxResults: 6 });
      setAiCards(
        res.alternatives.map((a) => ({
          product: a.product,
          badge: `Similarity ${a.similarityScore}`,
          explanation: a.explanation,
        }))
      );
    } catch (err) {
      setAiError(extractApiErrorMessage(err, 'AI service is currently unavailable.'));
    } finally {
      setAiLoading(false);
    }
  };

  useEffect(() => {
    if (!id) return;
    let active = true;

    setProductLoading(true);
    setProductError('');
    setReviewsLoading(true);
    setReviewsError('');
    setCartAlert(null);

    api
      .get<Product>(`/products/${id}`)
      .then((res) => {
        if (active) setProduct(res.data);
      })
      .catch((err) => {
        if (!active) return;
        if (axios.isAxiosError<ApiError>(err)) {
          setProductError(err.response?.data?.message || 'Failed to load product details.');
        } else {
          setProductError('Unable to reach the server.');
        }
      })
      .finally(() => {
        if (active) setProductLoading(false);
      });

    api
      .get<ProductReviewsResponse>(`/products/${id}/reviews`)
      .then((res) => {
        if (active) setReviewsData(res.data);
      })
      .catch((err) => {
        if (!active) return;
        if (axios.isAxiosError<ApiError>(err)) {
          setReviewsError(err.response?.data?.message || 'Failed to load reviews.');
        } else {
          setReviewsError('Unable to reach the server.');
        }
      })
      .finally(() => {
        if (active) setReviewsLoading(false);
      });

    return () => {
      active = false;
    };
  }, [id]);

  const handleAddToCart = async () => {
    if (!product || (product.stock ?? 0) === 0) return;
    setAdding(true);
    setCartAlert(null);

    try {
      await api.post('/cart/items', { productId: product.id, quantity: 1 });
      setCartAlert({ type: 'success', message: 'Added to cart!' });
    } catch (err) {
      if (axios.isAxiosError<ApiError>(err)) {
        setCartAlert({
          type: 'error',
          message: err.response?.data?.message || 'Could not add item to cart.',
        });
      } else {
        setCartAlert({ type: 'error', message: 'Unable to reach the server.' });
      }
    } finally {
      setAdding(false);
    }
  };

  const outOfStock = (product?.stock ?? 0) <= 0;
  const discount = Number(product?.discount ?? 0);

  return (
    <section className="max-w-4xl mx-auto px-4 py-10 space-y-8">
      <Link
        to="/"
        className="inline-flex items-center text-sm font-medium text-primary hover:underline"
      >
        ← Back to Products
      </Link>

      {/* Product Details Card */}
      <div className="bg-white rounded-2xl shadow-soft border border-purple-100 p-8">
        {productLoading && <p className="text-gray-500">Loading product...</p>}

        {!productLoading && productError && (
          <div
            role="alert"
            className="rounded-lg bg-red-50 border border-red-200 text-red-700 text-sm px-4 py-3"
          >
            {productError}
          </div>
        )}

        {!productLoading && !productError && product && (
          <div className="space-y-6">
            <div className="flex flex-col sm:flex-row sm:items-start sm:justify-between gap-4">
              <div>
                {product.brand && (
                  <p className="text-xs font-semibold uppercase tracking-wider text-gold mb-1">
                    {product.brand}
                  </p>
                )}
                <h1 className="text-3xl font-bold text-gray-900">{product.name}</h1>
              </div>

              <div className="sm:text-right">
                <p className="text-3xl font-bold text-primary">
                  ₹{Number(product.price).toFixed(2)}
                </p>
                {discount > 0 && (
                  <span className="inline-block mt-1 px-2.5 py-0.5 rounded-full bg-gold/15 text-amber-800 text-xs font-semibold">
                    {discount}% OFF
                  </span>
                )}
              </div>
            </div>

            {product.description && (
              <p className="text-gray-600 leading-relaxed">{product.description}</p>
            )}

            <div className="grid grid-cols-2 sm:grid-cols-3 gap-4 pt-2">
              {product.color && (
                <div className="rounded-xl bg-purple-50/60 px-4 py-3">
                  <p className="text-xs text-gray-500">Color</p>
                  <p className="text-sm font-semibold text-gray-900">{product.color}</p>
                </div>
              )}
              {product.size && (
                <div className="rounded-xl bg-purple-50/60 px-4 py-3">
                  <p className="text-xs text-gray-500">Size</p>
                  <p className="text-sm font-semibold text-gray-900">{product.size}</p>
                </div>
              )}
              <div className="rounded-xl bg-purple-50/60 px-4 py-3">
                <p className="text-xs text-gray-500">Stock</p>
                {outOfStock ? (
                  <p className="text-sm font-semibold text-red-600">Out of stock</p>
                ) : (
                  <p className="text-sm font-semibold text-green-700">
                    {product.stock} available
                  </p>
                )}
              </div>
            </div>

            {cartAlert && (
              <div
                role="alert"
                className={
                  cartAlert.type === 'success'
                    ? 'rounded-lg bg-green-50 border border-green-200 text-green-700 text-sm px-4 py-3'
                    : 'rounded-lg bg-red-50 border border-red-200 text-red-700 text-sm px-4 py-3'
                }
              >
                {cartAlert.message}
              </div>
            )}

            <div className="flex flex-wrap gap-3">
              <button
                type="button"
                disabled={outOfStock || adding}
                onClick={handleAddToCart}
                className="w-full sm:w-auto px-8 py-3 rounded-xl bg-primary text-white font-semibold hover:bg-purple-700 disabled:bg-gray-300 disabled:cursor-not-allowed transition"
              >
                {outOfStock ? 'Out of stock' : adding ? 'Adding...' : 'Add to cart'}
              </button>
              <button
                type="button"
                disabled={wishlisting}
                onClick={() => void handleSaveToWishlist()}
                className="px-5 py-3 rounded-xl border border-purple-200 text-gray-700 text-sm font-semibold hover:bg-purple-50 disabled:opacity-50 transition"
              >
                {wishlisting ? 'Saving...' : 'Save to Wishlist'}
              </button>
              <button
                type="button"
                disabled={aiLoading}
                onClick={() => void handleLoadOutfit()}
                className="px-5 py-3 rounded-xl border border-primary text-primary text-sm font-semibold hover:bg-purple-50 disabled:opacity-50 transition"
              >
                AI Outfit Match
              </button>
              <button
                type="button"
                disabled={aiLoading}
                onClick={() => void handleLoadAlternatives()}
                className="px-5 py-3 rounded-xl border border-gold text-amber-800 text-sm font-semibold hover:bg-amber-50 disabled:opacity-50 transition"
              >
                Brand Alternatives
              </button>
            </div>
          </div>
        )}
      </div>

      {/* Inline AI Recommendations Card */}
      {(aiLoading || aiError || aiTitle) && (
        <div className="bg-white rounded-2xl shadow-soft border border-purple-100 p-8 space-y-4">
          <h2 className="text-xl font-bold text-gray-900">
            {aiTitle || 'AI Recommendations'} <span className="text-gold">•</span>
          </h2>
          {aiLoading && <p className="text-sm text-gray-500">Finding recommendations...</p>}
          {!aiLoading && aiError && (
            <div
              role="alert"
              className="rounded-lg bg-red-50 border border-red-200 text-red-700 text-sm px-4 py-3"
            >
              {aiError}
            </div>
          )}
          {!aiLoading && !aiError && <AiProductGrid items={aiCards} />}
        </div>
      )}

      {/* Reviews Card */}
      <div className="bg-white rounded-2xl shadow-soft border border-purple-100 p-8">
        <div className="flex flex-wrap items-center justify-between gap-2 mb-6">
          <h2 className="text-xl font-bold text-gray-900">Customer Reviews</h2>
          {reviewsData && (
            <div className="flex items-center gap-2 text-sm">
              <span className="text-gold text-base tracking-tight">
                {renderStars(reviewsData.averageRating)}
              </span>
              <span className="font-semibold text-gray-900">
                {Number(reviewsData.averageRating).toFixed(2)}
              </span>
              <span className="text-gray-500">
                ({reviewsData.reviewCount}{' '}
                {reviewsData.reviewCount === 1 ? 'review' : 'reviews'})
              </span>
            </div>
          )}
        </div>

        {reviewsLoading && <p className="text-gray-500">Loading reviews...</p>}

        {!reviewsLoading && reviewsError && (
          <div
            role="alert"
            className="rounded-lg bg-red-50 border border-red-200 text-red-700 text-sm px-4 py-3"
          >
            {reviewsError}
          </div>
        )}

        {!reviewsLoading && !reviewsError && reviewsData && reviewsData.items.length === 0 && (
          <p className="text-gray-500">No reviews yet.</p>
        )}

        {!reviewsLoading && !reviewsError && reviewsData && reviewsData.items.length > 0 && (
          <div className="space-y-4">
            {reviewsData.items.map((review) => (
              <div
                key={review.id}
                className="rounded-xl border border-purple-100 p-5 space-y-1.5"
              >
                <div className="flex items-center justify-between gap-2">
                  <span className="text-sm font-semibold text-gray-900">
                    {review.userName}
                  </span>
                  <span className="text-xs text-gray-400">
                    {new Date(review.createdAt).toLocaleDateString()}
                  </span>
                </div>
                <p className="text-gold text-sm">{renderStars(review.rating)}</p>
                <h3 className="text-sm font-semibold text-gray-800">{review.title}</h3>
                {review.comment && (
                  <p className="text-sm text-gray-600">{review.comment}</p>
                )}
              </div>
            ))}
          </div>
        )}
      </div>
    </section>
  );
}
