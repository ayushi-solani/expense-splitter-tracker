import { useState } from 'react'
import { Link, Navigate } from 'react-router-dom'
import { useAuth } from '../auth/AuthContext'
import Alert from '../components/Alert'
import { getErrorMessage } from '../utils/errors'

export default function RegisterPage() {
    const { register, isLoggedIn } = useAuth()
    const [name, setName] = useState('')
    const [email, setEmail] = useState('')
    const [password, setPassword] = useState('')
    const [error, setError] = useState('')
    const [busy, setBusy] = useState(false)

    if (isLoggedIn) {
        return <Navigate to="/groups" replace />
    }

    async function handleSubmit(event) {
        event.preventDefault()
        setError('')
        setBusy(true)
        try {
            await register(name.trim(), email.trim(), password)
        } catch (err) {
            setError(getErrorMessage(err))
        } finally {
            setBusy(false)
        }
    }

    return (
        <div className="auth-page">
            <div className="card auth-card">
                <h1>Create an account</h1>
                <Alert>{error}</Alert>
                <form onSubmit={handleSubmit}>
                    <div className="field">
                        <label htmlFor="name">Name</label>
                        <input id="name" required autoFocus value={name}
                               onChange={(e) => setName(e.target.value)} />
                    </div>
                    <div className="field">
                        <label htmlFor="email">Email</label>
                        <input id="email" type="email" required value={email}
                               onChange={(e) => setEmail(e.target.value)} />
                    </div>
                    <div className="field">
                        <label htmlFor="password">Password (at least 6 characters)</label>
                        <input id="password" type="password" required minLength={6} value={password}
                               onChange={(e) => setPassword(e.target.value)} />
                    </div>
                    <button className="btn btn-primary" type="submit" disabled={busy}>
                        {busy ? 'Creating account...' : 'Create account'}
                    </button>
                </form>
                <p className="muted switch">
                    Already have an account? <Link to="/login">Log in</Link>
                </p>
            </div>
        </div>
    )
}