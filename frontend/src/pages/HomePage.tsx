import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { extractApiErrorMessage } from '../lib/api';
import { categoryService, type Category } from '../services/categoryService';
import { productService } from '../services/productService';
import type { Product } from '../types';

export default function HomePage() {
  const [products, setProducts] = useState<Product[]>([]);
  const [categories, setCategories] = useState<Category[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const [searchInput, setSearchInput] = useState('');
  const [debouncedQuery, setDebouncedQuery] = useState('');
  const [categoryId, setCategoryId] = useState<string>('');
  const [sort, setSort] = useState('newest');
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [totalItems, setTotalItems] = useState(0);

  // Load categories once for the filter dropdown
  useEffect(() => {
    let active = true;
    categoryService
      .getCategories()
      .then((list) => {
        if (active) setCategories(list);
      })
      .catch(() => {
        // Non-blocking: search and sorting still work if categories fail to load
      });
    return () => {
      active = false;
    };
  }, []);

  // Debounce search query by 400 ms and reset to page 0
  useEffect(() => {
    const timer = window.setTimeout(() => {
      setDebouncedQuery(searchInput.trim());
      setPage(0);
    }, 400);
    return () => window.clearTimeout(timer);
  }, [searchInput]);

  useEffect(() => {
    let active = true;
    setLoading(true);
    setError('');

    productService
      .getProducts({
        q: debouncedQuery || undefined,
        categoryId: categoryId ? Number(categoryId) : undefined,
        sort,
        page,
        size: 9,
      })
      .then((data) => {
        if (!active) return;
        setProducts(data.items);
        setTotalPages(data.totalPages);
        setTotalItems(data.totalItems);
      })
      .catch((err) => {
        if (active) {
          setError(extractApiErrorMessage(err, 'Failed to load products.'));
        }
      })
      .finally(() => {
        if (active) setLoading(false);
      });

    return () => {
      active = false;
    };
  }, [debouncedQuery, categoryId, sort, page]);

  return (
    <section className="max-w-5xl mx-auto px-4 py-10 space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
        <h1 className="text-2xl font-bold text-gray-900">
          Products <span className="text-gold">•</span>
        </h1>
        <span className="text-sm text-gray-500">
          {totalItems} {totalItems === 1 ? 'item' : 'items'}
        </span>
      </div>

      {/* Search, Category Filter & Sort Bar */}
      <div className="flex flex-col sm:flex-row gap-3">
        <input
          type="search"
          value={searchInput}
          onChange={(e) => setSearchInput(e.target.value)}
          placeholder="Search products or brands..."
          className="flex-1 rounded-xl border border-purple-200 px-4 py-2.5 text-sm focus:outline-none focus:ring-2 focus:ring-primary"
        />
        <select
          aria-label="Filter by category"
          value={categoryId}
          onChange={(e) => {
            setCategoryId(e.target.value);
            setPage(0);
          }}
          className="rounded-xl border border-purple-200 bg-white px-4 py-2.5 text-sm text-gray-700 focus:outline-none focus:ring-2 focus:ring-primary"
        >
          <option value="">All categories</option>
          {categories.map((cat) => (
            <option key={cat.id} value={cat.id}>
              {cat.name}
            </option>
          ))}
        </select>
        <select
          aria-label="Sort products"
          value={sort}
          onChange={(e) => {
            setSort(e.target.value);
            setPage(0);
          }}
          className="rounded-xl border border-purple-200 bg-white px-4 py-2.5 text-sm text-gray-700 focus:outline-none focus:ring-2 focus:ring-primary"
        >
          <option value="newest">Newest</option>
          <option value="price_asc">Price low to high</option>
          <option value="price_desc">Price high to low</option>
          <option value="name_asc">Name A-Z</option>
          <option value="rating_desc">Top rated</option>
        </select>
      </div>

      {loading && <p className="text-gray-500">Loading products...</p>}

      {error && (
        <div
          role="alert"
          className="rounded-lg bg-red-50 border border-red-200 text-red-700 text-sm px-4 py-3"
        >
          {error}
        </div>
      )}

      {!loading && !error && products.length === 0 && (
        <p className="text-gray-500">
          {debouncedQuery || categoryId
            ? 'No products match your search'
            : 'No products found.'}
        </p>
      )}

      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-6">
        {products.map((product) => (
          <Link
            key={product.id}
            to={`/products/${product.id}`}
            className="bg-white rounded-2xl shadow-soft border border-purple-100 p-6 flex flex-col justify-between hover:border-primary/50 hover:shadow-md transition"
          >
            <h2 className="text-lg font-semibold text-gray-900 mb-3">
              {product.name}
            </h2>
            <p className="text-xl font-bold text-primary">
              ₹{Number(product.price).toFixed(2)}
            </p>
          </Link>
        ))}
      </div>

      {/* Pagination Controls */}
      {!loading && !error && totalPages > 1 && (
        <div className="flex items-center justify-center gap-4 pt-4">
          <button
            type="button"
            disabled={page <= 0}
            onClick={() => setPage((p) => Math.max(0, p - 1))}
            className="px-4 py-2 rounded-lg border border-purple-200 text-sm font-medium text-primary hover:bg-purple-50 disabled:text-gray-300 disabled:hover:bg-white disabled:cursor-not-allowed"
          >
            Previous
          </button>
          <span className="text-sm text-gray-600">
            Page {page + 1} of {totalPages}
          </span>
          <button
            type="button"
            disabled={page + 1 >= totalPages}
            onClick={() => setPage((p) => p + 1)}
            className="px-4 py-2 rounded-lg border border-purple-200 text-sm font-medium text-primary hover:bg-purple-50 disabled:text-gray-300 disabled:hover:bg-white disabled:cursor-not-allowed"
          >
            Next
          </button>
        </div>
      )}
    </section>
  );
}
