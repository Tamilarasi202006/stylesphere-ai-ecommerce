import { FormEvent, useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import axios from 'axios';
import api from '../lib/api';
import type {
  ApiError,
  CartResponse,
  CouponPreviewResponse,
  OrderResponse,
} from '../types';

interface ShippingFields {
  fullName: string;
  phone: string;
  addressLine: string;
  city: string;
  state: string;
  postalCode: string;
  country: string;
}

type FieldErrors = Partial<Record<keyof ShippingFields, string>>;

export default function CheckoutPage() {
  const navigate = useNavigate();

  const [cart, setCart] = useState<CartResponse | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const [shipping, setShipping] = useState<ShippingFields>({
    fullName: '',
    phone: '',
    addressLine: '',
    city: '',
    state: '',
    postalCode: '',
    country: 'India',
  });
  const [fieldErrors, setFieldErrors] = useState<FieldErrors>({});

  const [couponCode, setCouponCode] = useState('');
  const [applyingCoupon, setApplyingCoupon] = useState(false);
  const [couponPreview, setCouponPreview] = useState<CouponPreviewResponse | null>(null);
  const [couponError, setCouponError] = useState('');

  const [submitting, setSubmitting] = useState(false);

  useEffect(() => {
    let active = true;
    api
      .get<CartResponse>('/cart')
      .then((res) => {
        if (active) setCart(res.data);
      })
      .catch((err) => {
        if (!active) return;
        if (axios.isAxiosError<ApiError>(err)) {
          setError(err.response?.data?.message || 'Failed to load your cart.');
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

  const updateField = (field: keyof ShippingFields, value: string) => {
    setShipping((prev) => ({ ...prev, [field]: value }));
    if (fieldErrors[field]) {
      setFieldErrors((prev) => ({ ...prev, [field]: undefined }));
    }
  };

  const validateForm = (): FieldErrors => {
    const errors: FieldErrors = {};
    if (!shipping.fullName.trim()) errors.fullName = 'Full name is required.';
    if (!/^[6-9]\d{9}$/.test(shipping.phone.trim())) {
      errors.phone = 'Enter a valid 10-digit Indian phone number.';
    }
    if (!shipping.addressLine.trim()) errors.addressLine = 'Address line is required.';
    if (!shipping.city.trim()) errors.city = 'City is required.';
    if (!shipping.state.trim()) errors.state = 'State is required.';
    if (!/^\d{6}$/.test(shipping.postalCode.trim())) {
      errors.postalCode = 'Enter a valid 6-digit postal code.';
    }
    if (!shipping.country.trim()) errors.country = 'Country is required.';
    return errors;
  };

  const handleApplyCoupon = async () => {
    const code = couponCode.trim();
    if (!code) {
      setCouponError('Please enter a coupon code.');
      setCouponPreview(null);
      return;
    }

    setApplyingCoupon(true);
    setCouponError('');
    setCouponPreview(null);

    try {
      const res = await api.post<CouponPreviewResponse>('/coupons/validate', { code });
      setCouponPreview(res.data);
    } catch (err) {
      if (axios.isAxiosError<ApiError>(err)) {
        setCouponError(err.response?.data?.message || 'Invalid coupon code.');
      } else {
        setCouponError('Unable to validate coupon.');
      }
    } finally {
      setApplyingCoupon(false);
    }
  };

  const handleSubmit = async (e: FormEvent) => {
    e.preventDefault();
    if (submitting) return;

    const errors = validateForm();
    if (Object.keys(errors).length > 0) {
      setFieldErrors(errors);
      return;
    }

    setError('');
    setSubmitting(true);

    const shippingAddress = `${shipping.fullName.trim()}, ${shipping.phone.trim()}, ${shipping.addressLine.trim()}, ${shipping.city.trim()}, ${shipping.state.trim()} ${shipping.postalCode.trim()}, ${shipping.country.trim()}`;

    const trimmedCoupon = couponCode.trim();
    const payload: {
      shippingAddress: string;
      paymentMethod: 'COD';
      couponCode?: string;
    } = {
      shippingAddress,
      paymentMethod: 'COD',
    };
    if (trimmedCoupon) {
      payload.couponCode = trimmedCoupon;
    }

    try {
      const res = await api.post<OrderResponse>('/orders', payload);
      navigate(`/orders/${res.data.id}`, {
        replace: true,
        state: { order: res.data },
      });
    } catch (err) {
      if (axios.isAxiosError<ApiError>(err)) {
        setError(err.response?.data?.message || 'Could not place your order.');
      } else {
        setError('Unable to reach the server. Please try again.');
      }
    } finally {
      setSubmitting(false);
    }
  };

  // Compute product-level subtotal before discount vs server cartTotal
  const subtotalBeforeDiscount = cart
    ? cart.items.reduce((sum, item) => sum + Number(item.price) * item.quantity, 0)
    : 0;
  const cartTotal = cart ? Number(cart.cartTotal) : 0;
  const productDiscount = Math.max(0, subtotalBeforeDiscount - cartTotal);

  return (
    <section className="max-w-5xl mx-auto px-4 py-10 space-y-6">
      <div className="flex items-center justify-between">
        <h1 className="text-2xl font-bold text-gray-900">
          Checkout <span className="text-gold">•</span>
        </h1>
        <Link to="/cart" className="text-sm font-medium text-primary hover:underline">
          ← Back to Cart
        </Link>
      </div>

      {error && (
        <div
          role="alert"
          className="rounded-lg bg-red-50 border border-red-200 text-red-700 text-sm px-4 py-3"
        >
          {error}
        </div>
      )}

      {loading && <p className="text-gray-500">Loading checkout...</p>}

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
          {/* Shipping Form */}
          <form
            onSubmit={handleSubmit}
            noValidate
            className="lg:col-span-2 bg-white rounded-2xl shadow-soft border border-purple-100 p-6 space-y-5"
          >
            <h2 className="text-lg font-bold text-gray-900">Shipping Address</h2>

            <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
              <div>
                <label htmlFor="fullName" className="block text-sm font-medium text-gray-700 mb-1">
                  Full Name
                </label>
                <input
                  id="fullName"
                  type="text"
                  value={shipping.fullName}
                  onChange={(e) => updateField('fullName', e.target.value)}
                  className="w-full rounded-lg border border-gray-300 px-3 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-primary"
                />
                {fieldErrors.fullName && (
                  <p className="text-xs text-red-600 mt-1">{fieldErrors.fullName}</p>
                )}
              </div>

              <div>
                <label htmlFor="phone" className="block text-sm font-medium text-gray-700 mb-1">
                  Phone Number
                </label>
                <input
                  id="phone"
                  type="tel"
                  placeholder="9876543210"
                  maxLength={10}
                  value={shipping.phone}
                  onChange={(e) => updateField('phone', e.target.value)}
                  className="w-full rounded-lg border border-gray-300 px-3 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-primary"
                />
                {fieldErrors.phone && (
                  <p className="text-xs text-red-600 mt-1">{fieldErrors.phone}</p>
                )}
              </div>
            </div>

            <div>
              <label htmlFor="addressLine" className="block text-sm font-medium text-gray-700 mb-1">
                Address Line
              </label>
              <input
                id="addressLine"
                type="text"
                value={shipping.addressLine}
                onChange={(e) => updateField('addressLine', e.target.value)}
                className="w-full rounded-lg border border-gray-300 px-3 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-primary"
              />
              {fieldErrors.addressLine && (
                <p className="text-xs text-red-600 mt-1">{fieldErrors.addressLine}</p>
              )}
            </div>

            <div className="grid grid-cols-1 sm:grid-cols-3 gap-4">
              <div>
                <label htmlFor="city" className="block text-sm font-medium text-gray-700 mb-1">
                  City
                </label>
                <input
                  id="city"
                  type="text"
                  value={shipping.city}
                  onChange={(e) => updateField('city', e.target.value)}
                  className="w-full rounded-lg border border-gray-300 px-3 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-primary"
                />
                {fieldErrors.city && (
                  <p className="text-xs text-red-600 mt-1">{fieldErrors.city}</p>
                )}
              </div>

              <div>
                <label htmlFor="state" className="block text-sm font-medium text-gray-700 mb-1">
                  State
                </label>
                <input
                  id="state"
                  type="text"
                  value={shipping.state}
                  onChange={(e) => updateField('state', e.target.value)}
                  className="w-full rounded-lg border border-gray-300 px-3 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-primary"
                />
                {fieldErrors.state && (
                  <p className="text-xs text-red-600 mt-1">{fieldErrors.state}</p>
                )}
              </div>

              <div>
                <label htmlFor="postalCode" className="block text-sm font-medium text-gray-700 mb-1">
                  Postal Code
                </label>
                <input
                  id="postalCode"
                  type="text"
                  maxLength={6}
                  placeholder="600001"
                  value={shipping.postalCode}
                  onChange={(e) => updateField('postalCode', e.target.value)}
                  className="w-full rounded-lg border border-gray-300 px-3 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-primary"
                />
                {fieldErrors.postalCode && (
                  <p className="text-xs text-red-600 mt-1">{fieldErrors.postalCode}</p>
                )}
              </div>
            </div>

            <div>
              <label htmlFor="country" className="block text-sm font-medium text-gray-700 mb-1">
                Country
              </label>
              <input
                id="country"
                type="text"
                value={shipping.country}
                onChange={(e) => updateField('country', e.target.value)}
                className="w-full rounded-lg border border-gray-300 px-3 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-primary"
              />
              {fieldErrors.country && (
                <p className="text-xs text-red-600 mt-1">{fieldErrors.country}</p>
              )}
            </div>

            {/* Optional Coupon Input */}
            <div className="border-t border-purple-100 pt-4 space-y-2">
              <label htmlFor="couponCode" className="block text-sm font-medium text-gray-700">
                Coupon Code (Optional)
              </label>
              <div className="flex gap-2">
                <input
                  id="couponCode"
                  type="text"
                  placeholder="e.g. SAVE20"
                  value={couponCode}
                  onChange={(e) => {
                    setCouponCode(e.target.value);
                    setCouponPreview(null);
                    setCouponError('');
                  }}
                  className="flex-1 rounded-lg border border-gray-300 px-3 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-primary"
                />
                <button
                  type="button"
                  disabled={applyingCoupon}
                  onClick={handleApplyCoupon}
                  className="px-5 py-2 rounded-lg border border-primary text-primary text-sm font-semibold hover:bg-purple-50 disabled:opacity-50 transition"
                >
                  {applyingCoupon ? 'Checking...' : 'Apply'}
                </button>
              </div>
              {couponError && <p className="text-xs text-red-600">{couponError}</p>}
              {couponPreview && (
                <p
                  className={
                    couponPreview.valid
                      ? 'text-xs text-green-700 font-medium'
                      : 'text-xs text-red-600 font-medium'
                  }
                >
                  {couponPreview.message}
                  {couponPreview.valid
                    ? ` (Estimated discount: −₹${Number(couponPreview.discountAmount).toFixed(2)})`
                    : ''}
                </p>
              )}
            </div>

            <div className="border-t border-purple-100 pt-4 flex items-center justify-between text-sm text-gray-600">
              <span>Payment Method</span>
              <span className="font-semibold text-gray-900">Cash on Delivery (COD)</span>
            </div>

            <button
              type="submit"
              disabled={submitting}
              className="w-full py-3 rounded-xl bg-primary text-white font-semibold hover:bg-purple-700 disabled:bg-gray-300 disabled:cursor-not-allowed transition"
            >
              {submitting ? 'Placing order...' : 'Place Order (COD)'}
            </button>
          </form>

          {/* Order Summary Card */}
          <div className="bg-white rounded-2xl shadow-soft border border-purple-100 p-6 space-y-4">
            <h2 className="text-lg font-bold text-gray-900">Order Summary</h2>

            <ul className="space-y-2 text-sm">
              {cart.items.map((item) => (
                <li key={item.productId} className="flex justify-between gap-2 text-gray-700">
                  <span>
                    {item.productName} <span className="text-gray-400">× {item.quantity}</span>
                  </span>
                  <span className="font-medium">
                    ₹{(Number(item.price) * item.quantity).toFixed(2)}
                  </span>
                </li>
              ))}
            </ul>

            <div className="border-t border-purple-100 pt-3 space-y-2 text-sm">
              <div className="flex justify-between text-gray-600">
                <span>Subtotal</span>
                <span>₹{subtotalBeforeDiscount.toFixed(2)}</span>
              </div>

              {productDiscount > 0 && (
                <div className="flex justify-between text-green-700">
                  <span>Discount</span>
                  <span>−₹{productDiscount.toFixed(2)}</span>
                </div>
              )}

              <div className="border-t border-purple-100 pt-2 flex justify-between text-base font-bold text-gray-900">
                <span>Total</span>
                <span className="text-primary">₹{cartTotal.toFixed(2)}</span>
              </div>
            </div>
          </div>
        </div>
      )}
    </section>
  );
}
