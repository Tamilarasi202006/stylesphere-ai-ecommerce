import { FormEvent, useState } from 'react';
import { extractApiErrorMessage } from '../../lib/api';
import { aiService, type AiProductItem } from '../../services/aiService';
import AiProductGrid from './AiProductGrid';

interface ChatMessage {
  sender: 'user' | 'assistant';
  text: string;
  intent?: string;
  products?: AiProductItem[];
  suggestions?: string[];
}

export default function AiAssistantWidget() {
  const [messages, setMessages] = useState<ChatMessage[]>([
    {
      sender: 'assistant',
      text: "Hi! I'm your StyleSphere AI Stylist. Ask me to plan an occasion outfit, build a budget bundle, search products, or find brand alternatives.",
      suggestions: [
        'Plan a wedding outfit under 8000',
        'Find a red party dress under 3000 from Zara',
        'Build a budget bundle under 5000',
      ],
    },
  ]);
  const [input, setInput] = useState('');
  const [loading, setLoading] = useState(false);

  const sendMessage = async (text: string) => {
    const trimmed = text.trim();
    if (!trimmed || loading) return;

    setMessages((prev) => [...prev, { sender: 'user', text: trimmed }]);
    setInput('');
    setLoading(true);

    try {
      const res = await aiService.assistantChat(trimmed);
      setMessages((prev) => [
        ...prev,
        {
          sender: 'assistant',
          text: res.assistantReply,
          intent: res.detectedIntent,
          products: res.recommendedProducts,
          suggestions: res.suggestedNextActions,
        },
      ]);
    } catch (err) {
      setMessages((prev) => [
        ...prev,
        {
          sender: 'assistant',
          text: extractApiErrorMessage(
            err,
            'AI assistant is temporarily unavailable. Please try again later.'
          ),
        },
      ]);
    } finally {
      setLoading(false);
    }
  };

  const handleSubmit = (e: FormEvent) => {
    e.preventDefault();
    void sendMessage(input);
  };

  return (
    <div className="space-y-4">
      <div className="space-y-4 max-h-[520px] overflow-y-auto pr-1">
        {messages.map((msg, idx) => (
          <div key={idx} className="space-y-3">
            <div
              className={
                msg.sender === 'user'
                  ? 'ml-auto max-w-lg rounded-2xl bg-primary text-white px-4 py-3 text-sm'
                  : 'mr-auto max-w-2xl rounded-2xl bg-purple-50 text-gray-800 px-4 py-3 text-sm space-y-2'
              }
            >
              {msg.intent && (
                <span className="inline-block px-2 py-0.5 rounded-full bg-gold/20 text-amber-800 text-[11px] font-semibold uppercase">
                  {msg.intent.replace('_', ' ')}
                </span>
              )}
              <p>{msg.text}</p>
            </div>

            {msg.products && msg.products.length > 0 && (
              <AiProductGrid items={msg.products.map((product) => ({ product }))} />
            )}

            {msg.suggestions && msg.suggestions.length > 0 && (
              <div className="flex flex-wrap gap-2">
                {msg.suggestions.map((suggestion) => (
                  <button
                    key={suggestion}
                    type="button"
                    onClick={() => void sendMessage(suggestion)}
                    className="px-3 py-1 rounded-full border border-purple-200 text-xs font-medium text-primary hover:bg-purple-50 transition"
                  >
                    {suggestion}
                  </button>
                ))}
              </div>
            )}
          </div>
        ))}
        {loading && <p className="text-sm text-gray-500">Thinking...</p>}
      </div>

      <form onSubmit={handleSubmit} className="flex gap-2 pt-2 border-t border-purple-100">
        <input
          type="text"
          value={input}
          onChange={(e) => setInput(e.target.value)}
          placeholder="Ask for an outfit, occasion look, budget bundle, or search..."
          className="flex-1 rounded-xl border border-purple-200 px-4 py-2.5 text-sm focus:outline-none focus:ring-2 focus:ring-primary"
        />
        <button
          type="submit"
          disabled={loading || !input.trim()}
          className="px-6 py-2.5 rounded-xl bg-primary text-white text-sm font-semibold hover:bg-purple-700 disabled:bg-gray-300 transition"
        >
          Send
        </button>
      </form>
    </div>
  );
}
