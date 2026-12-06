import { useState } from 'react'
import { Navigate, useLocation, useNavigate } from 'react-router-dom'
import { Alert } from '../components/Alert'
import { Button } from '../components/Button'
import { Card } from '../components/Card'
import { BrandClocheMark, FoodIllustration } from '../components/FoodIllustrations'
import { InputField } from '../components/FormFields'
import { useAuth } from '../hooks/useAuth'
import { formatApiError } from '../services/apiClient'

export function LoginPage() {
  const { isAuthenticated, login } = useAuth()
  const navigate = useNavigate()
  const location = useLocation()
  const redirectTo = location.state?.from?.pathname || '/'

  const [username, setUsername] = useState('')
  const [password, setPassword] = useState('')
  const [submitting, setSubmitting] = useState(false)
  const [error, setError] = useState('')

  if (isAuthenticated) {
    return <Navigate to={redirectTo} replace />
  }

  const handleSubmit = async (event) => {
    event.preventDefault()
    setError('')
    setSubmitting(true)
    try {
      await login({ username: username.trim(), password })
      navigate(redirectTo, { replace: true })
    } catch (err) {
      setError(formatApiError(err, 'Invalid username or password'))
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <div
      style={{
        minHeight: '100vh',
        display: 'flex',
        alignItems: 'center',
        justifyContent: 'center',
        padding: '1.5rem',
        backgroundColor: 'var(--color-bg-canvas)',
      }}
    >
      <div style={{ width: '100%', maxWidth: '430px' }} className="stack-md">
        <div style={{ textAlign: 'center' }} className="stack-sm">
          <div style={{ display: 'flex', justifyContent: 'center', alignItems: 'center', gap: '0.75rem' }}>
            <div className="brand-mark" style={{ width: 42, height: 42 }} aria-hidden="true">
              <BrandClocheMark size={22} />
            </div>
          </div>
          <div>
            <h1 className="page-title" style={{ fontSize: 'var(--text-xl)' }}>
              Anandham Night Food Monitor
            </h1>
            <p className="page-subtitle" style={{ margin: '0.25rem auto 0' }}>
              Hostel cooking rotation, kitchen cleaning, and daily night meal tracker
            </p>
          </div>
        </div>

        <Card className="login-card">
          <div
            style={{
              display: 'flex',
              alignItems: 'center',
              gap: '0.85rem',
              paddingBottom: '1rem',
              marginBottom: '1rem',
              borderBottom: '1px solid var(--color-border)',
            }}
          >
            <FoodIllustration kind="cooking-pot" size={54} />
            <div>
              <div style={{ fontWeight: 600, fontSize: 'var(--text-base)' }}>
                Sign in to your account
              </div>
              <div style={{ fontSize: 'var(--text-xs)', color: 'var(--color-text-muted)' }}>
                Use your hostel admin or member credentials
              </div>
            </div>
          </div>

          <form className="stack-md" onSubmit={handleSubmit}>
            <Alert tone="error">{error}</Alert>
            <InputField
              label="Username"
              name="username"
              value={username}
              onChange={(e) => setUsername(e.target.value)}
              autoComplete="username"
              placeholder="Enter your username"
              required
            />
            <InputField
              label="Password"
              name="password"
              type="password"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              autoComplete="current-password"
              placeholder="Enter your password"
              required
            />
            <Button type="submit" disabled={submitting} style={{ width: '100%' }}>
              {submitting ? 'Signing in...' : 'Sign In'}
            </Button>
          </form>
        </Card>
      </div>
    </div>
  )
}
