import axios from 'axios'

export const STORAGE_KEY = 'expense-tracker-auth'

// The Vite dev server forwards /api to the Spring Boot backend (see vite.config.js)
const client = axios.create({ baseURL: '/api' })

// Attach the login token to every request
client.interceptors.request.use((config) => {
  const saved = localStorage.getItem(STORAGE_KEY)
  if (saved) {
    try {
      const { token } = JSON.parse(saved)
      if (token) {
        config.headers.Authorization = `Bearer ${token}`
      }
    } catch {
      // A corrupted saved value is ignored; the user will simply have to log in again
    }
  }
  return config
})

// The API answers 403 when the token is missing or expired. Every normal error is a 400.
client.interceptors.response.use(
    (response) => response,
    (error) => {
      if (error.response?.status === 403 && localStorage.getItem(STORAGE_KEY)) {
        localStorage.removeItem(STORAGE_KEY)
        window.dispatchEvent(new Event('auth:expired'))
      }
      return Promise.reject(error)
    },
)

export default client