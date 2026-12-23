import { Navigate } from 'react-router-dom';
import { TOKEN_KEY } from '../lib/api';
import { getUserRole } from '../lib/auth';

interface AdminRouteProps {
  children: JSX.Element;
}

export default function AdminRoute({ children }: AdminRouteProps) {
  const token = localStorage.getItem(TOKEN_KEY);
  if (!token) {
    return <Navigate to="/login" replace />;
  }
  if (getUserRole() !== 'ADMIN') {
    return <Navigate to="/" replace />;
  }
  return children;
}
