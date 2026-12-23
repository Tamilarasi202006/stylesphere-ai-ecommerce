import { Link, useNavigate } from 'react-router-dom';
import { TOKEN_KEY } from '../lib/api';
import { getUserRole } from '../lib/auth';

interface NavbarProps {
  isAuthenticated: boolean;
  onAuthChange: () => void;
}

export default function Navbar({ isAuthenticated, onAuthChange }: NavbarProps) {
  const navigate = useNavigate();
  const isAdmin = isAuthenticated && getUserRole() === 'ADMIN';

  const handleLogout = () => {
    localStorage.removeItem(TOKEN_KEY);
    onAuthChange();
    navigate('/login', { replace: true });
  };

  return (
    <header className="bg-white border-b border-purple-100 shadow-sm">
      <div className="max-w-5xl mx-auto px-4 py-4 flex items-center justify-between">
        <Link
          to="/"
          className="text-2xl font-bold tracking-tight text-primary flex items-center gap-1"
        >
          StyleSphere
          <span className="text-gold text-lg">●</span>
        </Link>

        {isAuthenticated ? (
          <div className="flex items-center gap-4">
            <Link
              to="/ai"
              className="text-sm font-semibold text-primary hover:text-purple-700 transition"
            >
              AI Stylist
            </Link>
            <Link
              to="/wishlist"
              className="text-sm font-medium text-gray-700 hover:text-primary transition"
            >
              Wishlist
            </Link>
            <Link
              to="/cart"
              className="text-sm font-medium text-gray-700 hover:text-primary transition"
            >
              Cart
            </Link>
            <Link
              to="/orders"
              className="text-sm font-medium text-gray-700 hover:text-primary transition"
            >
              Orders
            </Link>
            {isAdmin && (
              <Link
                to="/admin"
                className="text-sm font-semibold text-gold hover:text-amber-600 transition"
              >
                Admin
              </Link>
            )}
            <button
              type="button"
              onClick={handleLogout}
              className="px-4 py-2 rounded-lg bg-primary text-white text-sm font-medium hover:bg-purple-700 transition"
            >
              Logout
            </button>
          </div>
        ) : (
          <Link
            to="/login"
            className="px-4 py-2 rounded-lg border border-primary text-primary text-sm font-medium hover:bg-purple-50 transition"
          >
            Login
          </Link>
        )}
      </div>
    </header>
  );
}
