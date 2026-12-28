import { NavLink, Outlet, useNavigate } from 'react-router-dom'
import { useAuth } from '../auth/AuthContext'

export default function Layout() {
    const { user, logout } = useAuth()
    const navigate = useNavigate()

    function handleLogout() {
        logout()
        navigate('/login')
    }

    return (
        <div>
            <header className="topbar">
                <span className="brand">Expense Splitter &amp; Tracker</span>
                <nav className="nav">
                    <NavLink to="/groups">Groups</NavLink>
                </nav>
                <div className="user">
                    <span className="muted">{user?.name}</span>
                    <button className="btn btn-ghost" onClick={handleLogout}>
                        Log out
                    </button>
                </div>
            </header>
            <main className="content">
                <Outlet />
            </main>
        </div>
    )
}