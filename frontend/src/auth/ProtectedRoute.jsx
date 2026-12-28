import { Navigate, Outlet, useLocation } from 'react-router-dom'
import { useAuth } from './AuthContext'

// Pages inside this route need a logged-in user; everyone else goes to the login page
export default function ProtectedRoute() {
    const { isLoggedIn } = useAuth()
    const location = useLocation()

    if (!isLoggedIn) {
        return <Navigate to="/login" replace state={{ from: location }} />
    }
    return <Outlet />
}