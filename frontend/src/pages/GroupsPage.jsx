import { useEffect, useState } from 'react'
import client from '../api/client'
import { useAuth } from '../auth/AuthContext'
import Alert from '../components/Alert'
import { getErrorMessage } from '../utils/errors'

const CURRENCIES = ['INR', 'USD', 'EUR', 'GBP', 'AED', 'AUD', 'CAD', 'JPY', 'SGD']

export default function GroupsPage() {
    const { user } = useAuth()
    const [groups, setGroups] = useState([])
    const [loading, setLoading] = useState(true)
    const [error, setError] = useState('')
    const [name, setName] = useState('')
    const [currency, setCurrency] = useState('INR')
    const [creating, setCreating] = useState(false)

    useEffect(() => {
        let cancelled = false
        client.get('/groups')
            .then(({ data }) => {
                if (!cancelled) setGroups([...data].sort((a, b) => b.id - a.id))
            })
            .catch((err) => {
                if (!cancelled) setError(getErrorMessage(err))
            })
            .finally(() => {
                if (!cancelled) setLoading(false)
            })
        return () => {
            cancelled = true
        }
    }, [])

    async function handleCreate(event) {
        event.preventDefault()
        setError('')
        setCreating(true)
        try {
            const { data } = await client.post('/groups', { name: name.trim(), defaultCurrency: currency })
            setGroups((previous) => [data, ...previous])
            setName('')
        } catch (err) {
            setError(getErrorMessage(err))
        } finally {
            setCreating(false)
        }
    }

    return (
        <div>
            <h1>Your groups</h1>
            <Alert>{error}</Alert>

            <form className="card" onSubmit={handleCreate}>
                <h2>Create a group</h2>
                <div className="form-row">
                    <div className="field">
                        <label htmlFor="group-name">Group name</label>
                        <input id="group-name" required value={name} placeholder="Goa trip"
                               onChange={(e) => setName(e.target.value)} />
                    </div>
                    <div className="field" style={{ maxWidth: 140 }}>
                        <label htmlFor="group-currency">Currency</label>
                        <select id="group-currency" value={currency} onChange={(e) => setCurrency(e.target.value)}>
                            {CURRENCIES.map((code) => (
                                <option key={code} value={code}>{code}</option>
                            ))}
                        </select>
                    </div>
                    <button className="btn btn-primary" type="submit" disabled={creating}>
                        {creating ? 'Creating...' : 'Create'}
                    </button>
                </div>
            </form>

            {loading ? (
                <p className="muted">Loading your groups...</p>
            ) : groups.length === 0 ? (
                <p className="muted">You are not in any group yet. Create one above.</p>
            ) : (
                <div className="grid">
                    {groups.map((group) => (
                        <div className="card" key={group.id}>
                            <div className="card-title">{group.name}</div>
                            <span className="pill">{group.defaultCurrency}</span>
                            <p className="muted">
                                {group.memberEmails.length} {group.memberEmails.length === 1 ? 'member' : 'members'}
                                {group.createdByEmail === user?.email ? ' - created by you' : ''}
                            </p>
                        </div>
                    ))}
                </div>
            )}
        </div>
    )
}