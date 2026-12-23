import { Link } from 'react-router-dom';
import type { AiProductItem } from '../../services/aiService';

export interface AiDisplayCard {
  product: AiProductItem;
  badge?: string;
  explanation?: string;
}

interface AiProductGridProps {
  items: AiDisplayCard[];
  emptyMessage?: string;
}

export default function AiProductGrid({
  items,
  emptyMessage = 'No matching recommendations found.',
}: AiProductGridProps) {
  if (items.length === 0) {
    return <p className="text-sm text-gray-500">{emptyMessage}</p>;
  }

  return (
    <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-4">
      {items.map(({ product, badge, explanation }) => (
        <Link
          key={`${badge ?? 'item'}-${product.id}`}
          to={`/products/${product.id}`}
          className="bg-white rounded-2xl border border-purple-100 shadow-soft p-5 flex flex-col gap-2 hover:border-primary/50 transition"
        >
          <div className="flex items-center justify-between gap-2">
            <span className="text-xs font-semibold uppercase tracking-wider text-gold">
              {badge || product.categoryName}
            </span>
            {product.brand && (
              <span className="text-xs text-gray-500">{product.brand}</span>
            )}
          </div>
          <h3 className="text-base font-semibold text-gray-900">{product.name}</h3>
          <div className="flex items-baseline gap-2">
            <span className="text-lg font-bold text-primary">
              ₹{Number(product.effectivePrice).toFixed(2)}
            </span>
            {Number(product.effectivePrice) < Number(product.price) && (
              <span className="text-xs text-gray-400 line-through">
                ₹{Number(product.price).toFixed(2)}
              </span>
            )}
          </div>
          {product.color && (
            <span className="text-xs text-gray-500">Color: {product.color}</span>
          )}
          {explanation && (
            <p className="text-xs text-gray-600 mt-1 border-t border-purple-50 pt-2">
              {explanation}
            </p>
          )}
        </Link>
      ))}
    </div>
  );
}
