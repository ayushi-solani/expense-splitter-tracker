import { useState } from 'react'
import { Link, Navigate, useLocation } from 'react-router-dom'
import { useAuth } from '../auth/AuthContext'
import Alert from '../components/Alert'
import { getErrorMessage } from '../utils/errors'

export default function LoginPage() {
    const { login, isLoggedIn } = useAuth()
    const location = useLocation()
    const [email, setEmail] = useState('')
    const [password, setPassword] = useState('')
    const [error, setError] = useState('')
    const [busy, setBusy] = useState(false)

    // Already logged in (or just logged in): go back to where the user was heading
    if (isLoggedIn) {
        return <Navigate to={location.state?.from?.pathname || '/groups'} replace />
    }

    async function handleSubmit(event) {
        event.preventDefault()
        setError('')
        setBusy(true)
        try {
            await login(email.trim(), password)
        } catch (err) {
            setError(getErrorMessage(err))
        } finally {
            setBusy(false)
        }
    }

    return (
        <div className="auth-page">
            <div className="card auth-card">
                <h1>Log in</h1>
                <Alert>{error}</Alert>
                <form onSubmit={handleSubmit}>
                    <div className="field">
                        <label htmlFor="email">Email</label>
                        <input id="email" type="email" required autoFocus value={email}
                               onChange={(e) => setEmail(e.target.value)} />
                    </div>
                    <div className="field">
                        <label htmlFor="password">Password</label>
                        <input id="password" type="password" required value={password}
                               onChange={(e) => setPassword(e.target.value)} />
                    </div>
                    <button className="btn btn-primary" type="submit" disabled={busy}>
                        {busy ? 'Logging in...' : 'Log in'}
                    </button>
                </form>
                <p className="muted switch">
                    New here? <Link to="/register">Create an account</Link>
                </p>
            </div>
        </div>
    )
}