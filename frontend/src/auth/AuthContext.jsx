import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react'
import client, { STORAGE_KEY } from '../api/client'

const AuthContext = createContext(null)

function loadSession() {
    try {
        return JSON.parse(localStorage.getItem(STORAGE_KEY))
    } catch {
        return null
    }
}

export function AuthProvider({ children }) {
    const [session, setSession] = useState(loadSession)

    const saveSession = useCallback((data) => {
        const next = { token: data.token, userId: data.userId, email: data.email, name: data.name }
        localStorage.setItem(STORAGE_KEY, JSON.stringify(next))
        setSession(next)
    }, [])

    const login = useCallback(async (email, password) => {
        const { data } = await client.post('/auth/login', { email, password })
        saveSession(data)
    }, [saveSession])

    const register = useCallback(async (name, email, password) => {
        const { data } = await client.post('/auth/register', { name, email, password })
        saveSession(data)
    }, [saveSession])

    const logout = useCallback(() => {
        localStorage.removeItem(STORAGE_KEY)
        setSession(null)
    }, [])

    // The API client fires this when the server says the token is no longer valid
    useEffect(() => {
        const onExpired = () => setSession(null)
        window.addEventListener('auth:expired', onExpired)
        return () => window.removeEventListener('auth:expired', onExpired)
    }, [])

    const value = useMemo(
        () => ({ user: session, isLoggedIn: Boolean(session?.token), login, register, logout }),
        [session, login, register, logout],
    )

    return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}

export function useAuth() {
    const context = useContext(AuthContext)
    if (!context) {
        throw new Error('useAuth must be used inside AuthProvider')
    }
    return context
}