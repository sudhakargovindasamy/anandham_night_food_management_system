import { createContext, useCallback, useEffect, useMemo, useState } from 'react'
import { authApi, notificationsApi } from '../services/api'
import { getStoredToken, setStoredToken } from '../services/apiClient'

export const AuthContext = createContext(null)

export function AuthProvider({ children }) {
  const [user, setUser] = useState(null)
  const [unreadCount, setUnreadCount] = useState(0)
  const [loading, setLoading] = useState(() => Boolean(getStoredToken()))

  const refreshUnreadCount = useCallback(async (profile) => {
    const activeUser = profile || user
    if (!activeUser?.memberId) {
      setUnreadCount(0)
      return
    }
    try {
      const data = await notificationsApi.my()
      setUnreadCount(data?.unreadCount || 0)
    } catch {
      // Non-blocking badge refresh
    }
  }, [user])

  const loadSession = useCallback(async () => {
    const token = getStoredToken()
    if (!token) {
      setUser(null)
      setUnreadCount(0)
      setLoading(false)
      return
    }
    try {
      const profile = await authApi.me()
      setUser(profile)
      if (profile?.memberId) {
        const notifData = await notificationsApi.my().catch(() => null)
        setUnreadCount(notifData?.unreadCount || 0)
      } else {
        setUnreadCount(0)
      }
    } catch {
      setStoredToken(null)
      setUser(null)
      setUnreadCount(0)
    } finally {
      setLoading(false)
    }
  }, [])

  useEffect(() => {
    loadSession()
  }, [loadSession])

  const login = useCallback(async (credentials) => {
    const response = await authApi.login(credentials)
    setStoredToken(response.token)
    setUser(response.user)
    if (response.user?.memberId) {
      const notifData = await notificationsApi.my().catch(() => null)
      setUnreadCount(notifData?.unreadCount || 0)
    } else {
      setUnreadCount(0)
    }
    return response.user
  }, [])

  const logout = useCallback(() => {
    setStoredToken(null)
    setUser(null)
    setUnreadCount(0)
  }, [])

  useEffect(() => {
    const onUnauthorized = () => {
      logout()
    }
    window.addEventListener('anandham:unauthorized', onUnauthorized)
    return () => window.removeEventListener('anandham:unauthorized', onUnauthorized)
  }, [logout])

  const value = useMemo(
    () => ({
      user,
      loading,
      unreadCount,
      setUnreadCount,
      refreshUnreadCount,
      refreshUser: loadSession,
      isAuthenticated: Boolean(user),
      isAdmin: user?.role === 'ADMIN',
      isMember: user?.role === 'MEMBER',
      login,
      logout,
    }),
    [user, loading, unreadCount, refreshUnreadCount, loadSession, login, logout]
  )

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}
