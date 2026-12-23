import { FormEvent, useState } from 'react';
import { extractApiErrorMessage } from '../lib/api';
import { aiService } from '../services/aiService';
import AiAssistantWidget from '../components/ai/AiAssistantWidget';
import AiProductGrid, { type AiDisplayCard } from '../components/ai/AiProductGrid';

type Tab = 'chat' | 'occasion' | 'budget' | 'outfit' | 'alternatives' | 'search';

export default function AiStudioPage() {
  const [activeTab, setActiveTab] = useState<Tab>('chat');
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');
  const [summaryText, setSummaryText] = useState('');
  const [results, setResults] = useState<AiDisplayCard[]>([]);

  // Shared form states
  const [occasion, setOccasion] = useState('Wedding');
  const [budget, setBudget] = useState('8000');
  const [color, setColor] = useState('');
  const [brand, setBrand] = useState('');
  const [productId, setProductId] = useState('1');
  const [searchQuery, setSearchQuery] = useState('red party dress under 3000 from zara');

  const switchTab = (tab: Tab) => {
    setActiveTab(tab);
    setError('');
    setSummaryText('');
    setResults([]);
  };

  const runTool = async (e: FormEvent) => {
    e.preventDefault();
    setLoading(true);
    setError('');
    setSummaryText('');
    setResults([]);

    try {
      if (activeTab === 'occasion') {
        const res = await aiService.recommendOccasion({
          occasion: occasion.trim(),
          budget: Number(budget),
          preferredColor: color.trim() || undefined,
          preferredBrand: brand.trim() || undefined,
        });
        setSummaryText(
          `${res.occasion} plan — Total: ₹${Number(res.totalPrice).toFixed(2)} | Remaining budget: ₹${Number(res.remainingBudget).toFixed(2)} | Score: ${res.recommendationScore}`
        );
        setResults(
          res.items.map((item) => ({
            product: item.product,
            badge: item.slot,
            explanation: item.explanation,
          }))
        );
      } else if (activeTab === 'budget') {
        const res = await aiService.recommendBudget({
          budget: Number(budget),
          preferredColor: color.trim() || undefined,
          preferredBrand: brand.trim() || undefined,
          occasion: occasion.trim() || undefined,
        });
        setSummaryText(
          `Bundle total: ₹${Number(res.totalPrice).toFixed(2)} | Remaining: ₹${Number(res.remainingBudget).toFixed(2)} | Savings: ₹${Number(res.savingsAmount).toFixed(2)}`
        );
        setResults(
          res.items.map((item) => ({
            product: item.product,
            badge: `Score ${item.score}`,
            explanation: item.explanation,
          }))
        );
      } else if (activeTab === 'outfit') {
        const res = await aiService.recommendOutfit({
          productId: Number(productId),
          occasion: occasion.trim() || undefined,
          budget: budget ? Number(budget) : undefined,
        });
        setSummaryText(`Complete outfit total: ₹${Number(res.totalPrice).toFixed(2)}`);
        setResults([
          { product: res.anchor, badge: 'Anchor Item' },
          ...res.slots.map((slot) => ({
            product: slot.product,
            badge: `${slot.slot} (Score ${slot.score})`,
          })),
        ]);
      } else if (activeTab === 'alternatives') {
        const res = await aiService.recommendAlternatives({
          productId: Number(productId),
          maxResults: 6,
        });
        setSummaryText(`Alternatives similar to ${res.originalProduct.name}`);
        setResults(
          res.alternatives.map((alt) => ({
            product: alt.product,
            badge: `Similarity ${alt.similarityScore}`,
            explanation: alt.explanation,
          }))
        );
      } else if (activeTab === 'search') {
        const res = await aiService.recommendSearch({
          query: searchQuery.trim(),
          maxResults: 10,
        });
        setSummaryText(
          `Found ${res.totalMatches} match(es) for "${res.query}".`
        );
        setResults(
          res.results.map((r) => ({
            product: r.product,
            badge: `Score ${r.score}`,
            explanation: r.explanation,
          }))
        );
      }
    } catch (err) {
      setError(
        extractApiErrorMessage(err, 'AI request failed. Please try again.')
      );
    } finally {
      setLoading(false);
    }
  };

  const tabs: Array<{ key: Tab; label: string }> = [
    { key: 'chat', label: 'Chat Assistant' },
    { key: 'occasion', label: 'Occasion Planner' },
    { key: 'budget', label: 'Budget Planner' },
    { key: 'outfit', label: 'Outfit Match' },
    { key: 'alternatives', label: 'Alternatives' },
    { key: 'search', label: 'Smart Search' },
  ];

  return (
    <section className="max-w-5xl mx-auto px-4 py-10 space-y-6">
      <div>
        <h1 className="text-2xl font-bold text-gray-900">
          AI Fashion Studio <span className="text-gold">•</span>
        </h1>
        <p className="text-sm text-gray-500 mt-1">
          Powered by StyleSphere&apos;s FastAPI recommendation engine.
        </p>
      </div>

      {/* Tab Selector */}
      <div className="flex flex-wrap gap-2">
        {tabs.map((t) => (
          <button
            key={t.key}
            type="button"
            onClick={() => switchTab(t.key)}
            className={
              activeTab === t.key
                ? 'px-4 py-2 rounded-xl bg-primary text-white text-sm font-semibold shadow-sm'
                : 'px-4 py-2 rounded-xl bg-white border border-purple-200 text-gray-700 text-sm font-medium hover:bg-purple-50'
            }
          >
            {t.label}
          </button>
        ))}
      </div>

      <div className="bg-white rounded-2xl shadow-soft border border-purple-100 p-6 space-y-6">
        {activeTab === 'chat' ? (
          <AiAssistantWidget />
        ) : (
          <>
            <form onSubmit={runTool} className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-3 items-end">
              {(activeTab === 'outfit' || activeTab === 'alternatives') && (
                <div>
                  <label className="block text-xs font-medium text-gray-600 mb-1">
                    Product ID
                  </label>
                  <input
                    type="number"
                    min={1}
                    required
                    value={productId}
                    onChange={(e) => setProductId(e.target.value)}
                    className="w-full rounded-lg border border-gray-300 px-3 py-2 text-sm"
                  />
                </div>
              )}

              {(activeTab === 'occasion' || activeTab === 'budget' || activeTab === 'outfit') && (
                <div>
                  <label className="block text-xs font-medium text-gray-600 mb-1">
                    Occasion
                  </label>
                  <input
                    type="text"
                    value={occasion}
                    onChange={(e) => setOccasion(e.target.value)}
                    placeholder="Wedding, Party, Office..."
                    className="w-full rounded-lg border border-gray-300 px-3 py-2 text-sm"
                  />
                </div>
              )}

              {(activeTab === 'occasion' || activeTab === 'budget' || activeTab === 'outfit') && (
                <div>
                  <label className="block text-xs font-medium text-gray-600 mb-1">
                    Budget (₹)
                  </label>
                  <input
                    type="number"
                    min={1}
                    required={activeTab !== 'outfit'}
                    value={budget}
                    onChange={(e) => setBudget(e.target.value)}
                    className="w-full rounded-lg border border-gray-300 px-3 py-2 text-sm"
                  />
                </div>
              )}

              {(activeTab === 'occasion' || activeTab === 'budget') && (
                <>
                  <div>
                    <label className="block text-xs font-medium text-gray-600 mb-1">
                      Preferred Color
                    </label>
                    <input
                      type="text"
                      value={color}
                      onChange={(e) => setColor(e.target.value)}
                      placeholder="Red, Black..."
                      className="w-full rounded-lg border border-gray-300 px-3 py-2 text-sm"
                    />
                  </div>
                  <div>
                    <label className="block text-xs font-medium text-gray-600 mb-1">
                      Preferred Brand
                    </label>
                    <input
                      type="text"
                      value={brand}
                      onChange={(e) => setBrand(e.target.value)}
                      placeholder="Zara, H&M..."
                      className="w-full rounded-lg border border-gray-300 px-3 py-2 text-sm"
                    />
                  </div>
                </>
              )}

              {activeTab === 'search' && (
                <div className="sm:col-span-2 lg:col-span-3">
                  <label className="block text-xs font-medium text-gray-600 mb-1">
                    Natural Language Query
                  </label>
                  <input
                    type="text"
                    required
                    value={searchQuery}
                    onChange={(e) => setSearchQuery(e.target.value)}
                    placeholder="e.g. red party dress under 3000 from zara"
                    className="w-full rounded-lg border border-gray-300 px-3 py-2 text-sm"
                  />
                </div>
              )}

              <button
                type="submit"
                disabled={loading}
                className="px-5 py-2.5 rounded-xl bg-primary text-white text-sm font-semibold hover:bg-purple-700 disabled:opacity-60 transition"
              >
                {loading ? 'Running...' : 'Run AI'}
              </button>
            </form>

            {error && (
              <div
                role="alert"
                className="rounded-lg bg-red-50 border border-red-200 text-red-700 text-sm px-4 py-3"
              >
                {error}
              </div>
            )}

            {summaryText && (
              <p className="text-sm font-semibold text-primary bg-purple-50 rounded-xl px-4 py-3">
                {summaryText}
              </p>
            )}

            {!loading && summaryText && <AiProductGrid items={results} />}
          </>
        )}
      </div>
    </section>
  );
}
