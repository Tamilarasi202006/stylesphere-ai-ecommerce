import { FormEvent, useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { extractApiErrorMessage } from '../lib/api';
import { formatDateTime } from '../lib/auth';
import {
  adminService,
  type AdminUserItem,
  type MonthlyRevenueItem,
  type ProductPayload,
  type TopCategoryItem,
} from '../services/adminService';
import { categoryService, type Category } from '../services/categoryService';
import { productService } from '../services/productService';
import OrderStatusBadge from '../components/OrderStatusBadge';
import type {
  AnalyticsSummaryResponse,
  OrderResponse,
  OrderStatusSummaryResponse,
  Product,
  TopProductResponse,
} from '../types';

type AdminTab = 'overview' | 'products' | 'categories' | 'orders' | 'users';
const ORDER_STATUSES = ['PLACED', 'CONFIRMED', 'SHIPPED', 'DELIVERED', 'CANCELLED'] as const;

export default function AdminPage() {
  const [tab, setTab] = useState<AdminTab>('overview');
  const [alert, setAlert] = useState<{ type: 'success' | 'error'; message: string } | null>(null);

  // Overview states
  const [summary, setSummary] = useState<AnalyticsSummaryResponse | null>(null);
  const [statusSummary, setStatusSummary] = useState<OrderStatusSummaryResponse | null>(null);
  const [monthlyRevenue, setMonthlyRevenue] = useState<MonthlyRevenueItem[]>([]);
  const [topProducts, setTopProducts] = useState<TopProductResponse[]>([]);
  const [topCategories, setTopCategories] = useState<TopCategoryItem[]>([]);
  const [overviewLoading, setOverviewLoading] = useState(true);

  // Management lists
  const [products, setProducts] = useState<Product[]>([]);
  const [categories, setCategories] = useState<Category[]>([]);
  const [orders, setOrders] = useState<OrderResponse[]>([]);
  const [users, setUsers] = useState<AdminUserItem[]>([]);

  // Product form
  const [editingProductId, setEditingProductId] = useState<number | null>(null);
  const [productForm, setProductForm] = useState<ProductPayload>({
    name: '',
    description: '',
    price: 0,
    discount: 0,
    stock: 0,
    brand: '',
    color: '',
    size: '',
    categoryId: 0,
  });

  // Category form
  const [editingCategoryId, setEditingCategoryId] = useState<number | null>(null);
  const [catName, setCatName] = useState('');
  const [catDesc, setCatDesc] = useState('');

  const loadOverview = useCallback(async () => {
    setOverviewLoading(true);
    try {
      const [sum, stat, monthly, topP, topC] = await Promise.all([
        adminService.getSummary(),
        adminService.getOrderStatusSummary(),
        adminService.getMonthlyRevenue(),
        adminService.getTopProducts(10),
        adminService.getTopCategories(10),
      ]);
      setSummary(sum);
      setStatusSummary(stat);
      setMonthlyRevenue(monthly);
      setTopProducts(topP);
      setTopCategories(topC);
    } catch (err) {
      setAlert({ type: 'error', message: extractApiErrorMessage(err, 'Failed to load analytics.') });
    } finally {
      setOverviewLoading(false);
    }
  }, []);

  const loadCatalog = useCallback(async () => {
    try {
      const [prodPage, cats] = await Promise.all([
        productService.getProducts({ page: 0, size: 50, sort: 'newest' }),
        categoryService.getCategories(),
      ]);
      setProducts(prodPage.items);
      setCategories(cats);
      setProductForm((prev) => ({
        ...prev,
        categoryId: prev.categoryId || (cats[0]?.id ?? 0),
      }));
    } catch (err) {
      setAlert({ type: 'error', message: extractApiErrorMessage(err, 'Failed to load catalog.') });
    }
  }, []);

  const loadOrders = useCallback(async () => {
    try {
      setOrders(await adminService.getOrders());
    } catch (err) {
      setAlert({ type: 'error', message: extractApiErrorMessage(err, 'Failed to load orders.') });
    }
  }, []);

  const loadUsers = useCallback(async () => {
    try {
      setUsers(await adminService.getUsers());
    } catch (err) {
      setAlert({ type: 'error', message: extractApiErrorMessage(err, 'Failed to load users.') });
    }
  }, []);

  useEffect(() => {
    void loadOverview();
    void loadCatalog();
    void loadOrders();
    void loadUsers();
  }, [loadOverview, loadCatalog, loadOrders, loadUsers]);

  // Product handlers
  const handleSaveProduct = async (e: FormEvent) => {
    e.preventDefault();
    setAlert(null);
    try {
      if (editingProductId) {
        await adminService.updateProduct(editingProductId, productForm);
        setAlert({ type: 'success', message: 'Product updated!' });
      } else {
        await adminService.createProduct(productForm);
        setAlert({ type: 'success', message: 'Product created!' });
      }
      setEditingProductId(null);
      setProductForm({
        name: '',
        description: '',
        price: 0,
        discount: 0,
        stock: 0,
        brand: '',
        color: '',
        size: '',
        categoryId: categories[0]?.id ?? 0,
      });
      await Promise.all([loadCatalog(), loadOverview()]);
    } catch (err) {
      setAlert({ type: 'error', message: extractApiErrorMessage(err, 'Could not save product.') });
    }
  };

  const handleEditProduct = (p: Product) => {
    setEditingProductId(p.id);
    setProductForm({
      name: p.name,
      description: p.description ?? '',
      price: Number(p.price),
      discount: Number(p.discount ?? 0),
      stock: Number(p.stock ?? 0),
      brand: p.brand ?? '',
      color: p.color ?? '',
      size: p.size ?? '',
      categoryId: p.categoryId ?? categories[0]?.id ?? 0,
    });
  };

  const handleDeleteProduct = async (id: number) => {
    if (!window.confirm('Delete this product?')) return;
    setAlert(null);
    try {
      await adminService.deleteProduct(id);
      setAlert({ type: 'success', message: 'Product deleted.' });
      await Promise.all([loadCatalog(), loadOverview()]);
    } catch (err) {
      setAlert({ type: 'error', message: extractApiErrorMessage(err, 'Could not delete product.') });
    }
  };

  const handleImageUpload = async (productId: number, file?: File) => {
    if (!file) return;
    setAlert(null);
    try {
      await adminService.uploadProductImage(productId, file);
      setAlert({ type: 'success', message: `Image uploaded for product #${productId}!` });
      await loadCatalog();
    } catch (err) {
      setAlert({ type: 'error', message: extractApiErrorMessage(err, 'Image upload failed.') });
    }
  };

  // Category handlers
  const handleSaveCategory = async (e: FormEvent) => {
    e.preventDefault();
    setAlert(null);
    try {
      if (editingCategoryId) {
        await adminService.updateCategory(editingCategoryId, { name: catName.trim(), description: catDesc.trim() });
        setAlert({ type: 'success', message: 'Category updated!' });
      } else {
        await adminService.createCategory({ name: catName.trim(), description: catDesc.trim() });
        setAlert({ type: 'success', message: 'Category created!' });
      }
      setEditingCategoryId(null);
      setCatName('');
      setCatDesc('');
      await loadCatalog();
    } catch (err) {
      setAlert({ type: 'error', message: extractApiErrorMessage(err, 'Could not save category.') });
    }
  };

  const handleDeleteCategory = async (id: number) => {
    if (!window.confirm('Delete this category?')) return;
    setAlert(null);
    try {
      await adminService.deleteCategory(id);
      setAlert({ type: 'success', message: 'Category deleted.' });
      await loadCatalog();
    } catch (err) {
      setAlert({ type: 'error', message: extractApiErrorMessage(err, 'Could not delete category.') });
    }
  };

  // Order status handler
  const handleStatusChange = async (orderId: number, status: string) => {
    setAlert(null);
    try {
      await adminService.updateOrderStatus(orderId, status);
      setAlert({ type: 'success', message: `Order #${orderId} updated to ${status}.` });
      await Promise.all([loadOrders(), loadOverview()]);
    } catch (err) {
      setAlert({ type: 'error', message: extractApiErrorMessage(err, 'Could not update order status.') });
    }
  };

  const maxMonthlyRev = Math.max(1, ...monthlyRevenue.map((m) => Number(m.revenue)));
  const lowStockCount = products.filter((p) => (p.stock ?? 0) <= 5).length;

  const tabs: Array<{ key: AdminTab; label: string }> = [
    { key: 'overview', label: 'Overview & Charts' },
    { key: 'products', label: 'Products & Inventory' },
    { key: 'categories', label: 'Categories' },
    { key: 'orders', label: 'Orders & Tracking' },
    { key: 'users', label: 'Users' },
  ];

  return (
    <section className="max-w-6xl mx-auto px-4 py-10 space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <h1 className="text-2xl font-bold text-gray-900">
          Admin Dashboard <span className="text-gold">•</span>
        </h1>
        {lowStockCount > 0 && (
          <span className="px-3 py-1 rounded-full bg-amber-100 text-amber-800 text-xs font-semibold">
            {lowStockCount} low/out-of-stock product(s)
          </span>
        )}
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

      {/* Tabs */}
      <div className="flex flex-wrap gap-2">
        {tabs.map((t) => (
          <button
            key={t.key}
            type="button"
            onClick={() => {
              setTab(t.key);
              setAlert(null);
            }}
            className={
              tab === t.key
                ? 'px-4 py-2 rounded-xl bg-primary text-white text-sm font-semibold'
                : 'px-4 py-2 rounded-xl bg-white border border-purple-200 text-gray-700 text-sm font-medium hover:bg-purple-50'
            }
          >
            {t.label}
          </button>
        ))}
      </div>

      {/* OVERVIEW & CHARTS */}
      {tab === 'overview' && (
        <div className="space-y-6">
          <div className="bg-white rounded-2xl shadow-soft border border-purple-100 p-6">
            <h2 className="text-lg font-bold text-gray-900 mb-4">Overview</h2>
            {overviewLoading && <p className="text-sm text-gray-500">Loading analytics...</p>}
            {summary && (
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

          {statusSummary && (
            <div className="bg-white rounded-2xl shadow-soft border border-purple-100 p-6">
              <h2 className="text-lg font-bold text-gray-900 mb-4">Orders by Status</h2>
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
            </div>
          )}

          {/* Monthly Revenue Bar Chart */}
          <div className="bg-white rounded-2xl shadow-soft border border-purple-100 p-6">
            <h2 className="text-lg font-bold text-gray-900 mb-4">Monthly Revenue</h2>
            {monthlyRevenue.length === 0 ? (
              <p className="text-sm text-gray-500">No revenue data yet.</p>
            ) : (
              <div className="space-y-3">
                {monthlyRevenue.map((m) => {
                  const pct = Math.max(4, Math.round((Number(m.revenue) / maxMonthlyRev) * 100));
                  return (
                    <div key={`${m.year}-${m.month}`} className="space-y-1">
                      <div className="flex justify-between text-xs text-gray-600">
                        <span className="font-semibold">
                          {String(m.month).padStart(2, '0')}/{m.year} ({m.orderCount} orders)
                        </span>
                        <span className="font-bold text-primary">
                          ₹{Number(m.revenue).toFixed(2)}
                        </span>
                      </div>
                      <div className="h-3 rounded-full bg-purple-100 overflow-hidden">
                        <div
                          className="h-full rounded-full bg-gradient-to-r from-primary to-gold"
                          style={{ width: `${pct}%` }}
                        />
                      </div>
                    </div>
                  );
                })}
              </div>
            )}
          </div>

          <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
            {/* Top Products */}
            <div className="bg-white rounded-2xl shadow-soft border border-purple-100 p-6">
              <h2 className="text-lg font-bold text-gray-900 mb-4">Top Products</h2>
              {topProducts.length === 0 ? (
                <p className="text-sm text-gray-500">No sales data yet.</p>
              ) : (
                <table className="w-full text-sm text-left">
                  <thead className="border-b border-purple-100 text-xs uppercase text-gray-500">
                    <tr>
                      <th className="py-2">Product</th>
                      <th className="py-2 text-right">Qty</th>
                      <th className="py-2 text-right">Revenue</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-purple-50">
                    {topProducts.map((p) => (
                      <tr key={p.productId}>
                        <td className="py-2 font-medium text-gray-900">{p.productName}</td>
                        <td className="py-2 text-right">{p.quantitySold}</td>
                        <td className="py-2 text-right font-semibold text-primary">
                          ₹{Number(p.revenue).toFixed(2)}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              )}
            </div>

            {/* Top Categories */}
            <div className="bg-white rounded-2xl shadow-soft border border-purple-100 p-6">
              <h2 className="text-lg font-bold text-gray-900 mb-4">Top Categories</h2>
              {topCategories.length === 0 ? (
                <p className="text-sm text-gray-500">No sales data yet.</p>
              ) : (
                <table className="w-full text-sm text-left">
                  <thead className="border-b border-purple-100 text-xs uppercase text-gray-500">
                    <tr>
                      <th className="py-2">Category</th>
                      <th className="py-2 text-right">Qty</th>
                      <th className="py-2 text-right">Revenue</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-purple-50">
                    {topCategories.map((c) => (
                      <tr key={c.categoryId}>
                        <td className="py-2 font-medium text-gray-900">{c.categoryName}</td>
                        <td className="py-2 text-right">{c.quantitySold}</td>
                        <td className="py-2 text-right font-semibold text-primary">
                          ₹{Number(c.revenue).toFixed(2)}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              )}
            </div>
          </div>
        </div>
      )}

      {/* PRODUCTS & INVENTORY */}
      {tab === 'products' && (
        <div className="space-y-6">
          <form
            onSubmit={handleSaveProduct}
            className="bg-white rounded-2xl shadow-soft border border-purple-100 p-6 space-y-4"
          >
            <h2 className="text-lg font-bold text-gray-900">
              {editingProductId ? `Edit Product #${editingProductId}` : 'Add Product'}
            </h2>
            <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-3">
              <input
                required
                placeholder="Name"
                value={productForm.name}
                onChange={(e) => setProductForm({ ...productForm, name: e.target.value })}
                className="rounded-lg border border-gray-300 px-3 py-2 text-sm"
              />
              <input
                required
                placeholder="Brand"
                value={productForm.brand}
                onChange={(e) => setProductForm({ ...productForm, brand: e.target.value })}
                className="rounded-lg border border-gray-300 px-3 py-2 text-sm"
              />
              <input
                required
                type="number"
                step="0.01"
                min="0.01"
                placeholder="Price"
                value={productForm.price || ''}
                onChange={(e) => setProductForm({ ...productForm, price: Number(e.target.value) })}
                className="rounded-lg border border-gray-300 px-3 py-2 text-sm"
              />
              <input
                type="number"
                step="0.01"
                min="0"
                max="100"
                placeholder="Discount %"
                value={productForm.discount}
                onChange={(e) =>
                  setProductForm({ ...productForm, discount: Number(e.target.value) })
                }
                className="rounded-lg border border-gray-300 px-3 py-2 text-sm"
              />
              <input
                required
                type="number"
                min="0"
                placeholder="Stock"
                value={productForm.stock}
                onChange={(e) => setProductForm({ ...productForm, stock: Number(e.target.value) })}
                className="rounded-lg border border-gray-300 px-3 py-2 text-sm"
              />
              <input
                placeholder="Color"
                value={productForm.color}
                onChange={(e) => setProductForm({ ...productForm, color: e.target.value })}
                className="rounded-lg border border-gray-300 px-3 py-2 text-sm"
              />
              <input
                placeholder="Size"
                value={productForm.size}
                onChange={(e) => setProductForm({ ...productForm, size: e.target.value })}
                className="rounded-lg border border-gray-300 px-3 py-2 text-sm"
              />
              <select
                required
                value={productForm.categoryId}
                onChange={(e) =>
                  setProductForm({ ...productForm, categoryId: Number(e.target.value) })
                }
                className="rounded-lg border border-gray-300 bg-white px-3 py-2 text-sm"
              >
                {categories.map((c) => (
                  <option key={c.id} value={c.id}>
                    {c.name}
                  </option>
                ))}
              </select>
            </div>
            <input
              placeholder="Description"
              value={productForm.description}
              onChange={(e) => setProductForm({ ...productForm, description: e.target.value })}
              className="w-full rounded-lg border border-gray-300 px-3 py-2 text-sm"
            />
            <div className="flex gap-2">
              <button
                type="submit"
                className="px-5 py-2 rounded-xl bg-primary text-white text-sm font-semibold hover:bg-purple-700"
              >
                {editingProductId ? 'Update Product' : 'Create Product'}
              </button>
              {editingProductId && (
                <button
                  type="button"
                  onClick={() => setEditingProductId(null)}
                  className="px-4 py-2 rounded-xl border border-gray-300 text-sm"
                >
                  Cancel
                </button>
              )}
            </div>
          </form>

          <div className="bg-white rounded-2xl shadow-soft border border-purple-100 p-6 overflow-x-auto">
            <table className="w-full text-sm text-left">
              <thead className="border-b border-purple-100 text-xs uppercase text-gray-500">
                <tr>
                  <th className="py-2 pr-3">ID</th>
                  <th className="py-2 pr-3">Product</th>
                  <th className="py-2 pr-3">Price</th>
                  <th className="py-2 pr-3">Stock</th>
                  <th className="py-2 pr-3">Image</th>
                  <th className="py-2 text-right">Actions</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-purple-50">
                {products.map((p) => {
                  const stock = p.stock ?? 0;
                  return (
                    <tr key={p.id}>
                      <td className="py-3 pr-3">{p.id}</td>
                      <td className="py-3 pr-3 font-medium text-gray-900">{p.name}</td>
                      <td className="py-3 pr-3">₹{Number(p.price).toFixed(2)}</td>
                      <td className="py-3 pr-3">
                        <span
                          className={`px-2 py-0.5 rounded-full text-xs font-semibold ${
                            stock === 0
                              ? 'bg-red-100 text-red-700'
                              : stock <= 5
                              ? 'bg-amber-100 text-amber-800'
                              : 'bg-green-100 text-green-700'
                          }`}
                        >
                          {stock}
                        </span>
                      </td>
                      <td className="py-3 pr-3">
                        <input
                          type="file"
                          accept="image/png,image/jpeg,image/webp"
                          onChange={(e) => void handleImageUpload(p.id, e.target.files?.[0])}
                          className="text-xs max-w-[160px]"
                        />
                      </td>
                      <td className="py-3 text-right space-x-2 whitespace-nowrap">
                        <button
                          type="button"
                          onClick={() => handleEditProduct(p)}
                          className="text-primary font-medium hover:underline"
                        >
                          Edit
                        </button>
                        <button
                          type="button"
                          onClick={() => void handleDeleteProduct(p.id)}
                          className="text-red-600 font-medium hover:underline"
                        >
                          Delete
                        </button>
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        </div>
      )}

      {/* CATEGORIES */}
      {tab === 'categories' && (
        <div className="space-y-6">
          <form
            onSubmit={handleSaveCategory}
            className="bg-white rounded-2xl shadow-soft border border-purple-100 p-6 flex flex-col sm:flex-row gap-3"
          >
            <input
              required
              placeholder="Category name"
              value={catName}
              onChange={(e) => setCatName(e.target.value)}
              className="flex-1 rounded-lg border border-gray-300 px-3 py-2 text-sm"
            />
            <input
              placeholder="Description (optional)"
              value={catDesc}
              onChange={(e) => setCatDesc(e.target.value)}
              className="flex-1 rounded-lg border border-gray-300 px-3 py-2 text-sm"
            />
            <button
              type="submit"
              className="px-5 py-2 rounded-xl bg-primary text-white text-sm font-semibold hover:bg-purple-700"
            >
              {editingCategoryId ? 'Update' : 'Add'}
            </button>
          </form>

          <div className="bg-white rounded-2xl shadow-soft border border-purple-100 p-6 overflow-x-auto">
            <table className="w-full text-sm text-left">
              <thead className="border-b border-purple-100 text-xs uppercase text-gray-500">
                <tr>
                  <th className="py-2 pr-3">ID</th>
                  <th className="py-2 pr-3">Name</th>
                  <th className="py-2 pr-3">Description</th>
                  <th className="py-2 text-right">Actions</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-purple-50">
                {categories.map((c) => (
                  <tr key={c.id}>
                    <td className="py-3 pr-3">{c.id}</td>
                    <td className="py-3 pr-3 font-medium text-gray-900">{c.name}</td>
                    <td className="py-3 pr-3 text-gray-600">{c.description || '—'}</td>
                    <td className="py-3 text-right space-x-2">
                      <button
                        type="button"
                        onClick={() => {
                          setEditingCategoryId(c.id);
                          setCatName(c.name);
                          setCatDesc(c.description ?? '');
                        }}
                        className="text-primary font-medium hover:underline"
                      >
                        Edit
                      </button>
                      <button
                        type="button"
                        onClick={() => void handleDeleteCategory(c.id)}
                        className="text-red-600 font-medium hover:underline"
                      >
                        Delete
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </div>
      )}

      {/* ORDERS & TRACKING */}
      {tab === 'orders' && (
        <div className="bg-white rounded-2xl shadow-soft border border-purple-100 p-6 overflow-x-auto">
          <table className="w-full text-sm text-left">
            <thead className="border-b border-purple-100 text-xs uppercase text-gray-500">
              <tr>
                <th className="py-2 pr-3">Order</th>
                <th className="py-2 pr-3">Status</th>
                <th className="py-2 pr-3">Payment</th>
                <th className="py-2 pr-3">Date</th>
                <th className="py-2 pr-3 text-right">Total</th>
                <th className="py-2 text-right">Update</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-purple-50">
              {orders.map((o) => (
                <tr key={o.id}>
                  <td className="py-3 pr-3 font-semibold text-primary">
                    <Link to={`/orders/${o.id}`} className="hover:underline">
                      #{o.id}
                    </Link>
                  </td>
                  <td className="py-3 pr-3">
                    <OrderStatusBadge status={o.status} />
                  </td>
                  <td className="py-3 pr-3 text-gray-600">{o.paymentStatus || '—'}</td>
                  <td className="py-3 pr-3 text-gray-500">{formatDateTime(o.createdAt)}</td>
                  <td className="py-3 pr-3 text-right font-semibold">
                    ₹{Number(o.totalAmount).toFixed(2)}
                  </td>
                  <td className="py-3 text-right">
                    <select
                      aria-label={`Update status for order ${o.id}`}
                      value={o.status}
                      disabled={o.status === 'CANCELLED'}
                      onChange={(e) => void handleStatusChange(o.id, e.target.value)}
                      className="rounded-lg border border-purple-200 bg-white px-2 py-1 text-xs disabled:opacity-50"
                    >
                      {ORDER_STATUSES.map((s) => (
                        <option key={s} value={s}>
                          {s}
                        </option>
                      ))}
                    </select>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      {/* USERS */}
      {tab === 'users' && (
        <div className="bg-white rounded-2xl shadow-soft border border-purple-100 p-6 overflow-x-auto">
          <table className="w-full text-sm text-left">
            <thead className="border-b border-purple-100 text-xs uppercase text-gray-500">
              <tr>
                <th className="py-2 pr-3">ID</th>
                <th className="py-2 pr-3">Name</th>
                <th className="py-2 pr-3">Email</th>
                <th className="py-2">Role</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-purple-50">
              {users.map((u) => (
                <tr key={u.id}>
                  <td className="py-3 pr-3">{u.id}</td>
                  <td className="py-3 pr-3 font-medium text-gray-900">{u.name}</td>
                  <td className="py-3 pr-3 text-gray-600">{u.email}</td>
                  <td className="py-3">
                    <span
                      className={`px-2 py-0.5 rounded-full text-xs font-semibold ${
                        u.role === 'ADMIN'
                          ? 'bg-amber-100 text-amber-800'
                          : 'bg-purple-100 text-primary'
                      }`}
                    >
                      {u.role}
                    </span>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </section>
  );
}
