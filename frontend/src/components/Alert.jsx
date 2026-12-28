export default function Alert({ children, kind = 'error' }) {
    if (!children) {
        return null
    }
    return (
        <div className={`alert alert-${kind}`} role="alert">
            {children}
        </div>
    )
}