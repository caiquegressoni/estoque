import { useCallback, useEffect, useMemo, useState } from 'react'
import { useAuth0 } from '@auth0/auth0-react'
import { request, setAccessTokenProvider } from '../services/api'
import { AuthSessionContext } from './AuthSessionContext'
const audience = import.meta.env.VITE_AUTH0_AUDIENCE

export function AuthSessionProvider({ children }) {
  const {
    getAccessTokenSilently,
    isAuthenticated,
    isLoading: authLoading,
    loginWithRedirect,
    logout: auth0Logout,
    user: auth0User,
  } = useAuth0()
  const [profileState, setProfileState] = useState({ subject: null, user: null, error: null })

  const refreshProfile = useCallback(async () => {
    const subject = auth0User?.sub
    if (!isAuthenticated || !subject) return

    try {
      const response = await request('/users/me')
      if (!response.ok) {
        throw new Error('A conta Auth0 ainda não está associada a um usuário do Estoque.')
      }
      const user = await response.json()
      setProfileState({ subject, user, error: null })
    } catch (error) {
      setProfileState({ subject, user: null, error: error.message || 'Não foi possível carregar o perfil do usuário.' })
    }
  }, [auth0User?.sub, isAuthenticated])

  useEffect(() => {
    setAccessTokenProvider(isAuthenticated
      ? () => getAccessTokenSilently({ authorizationParams: { audience } })
      : null)

    return () => setAccessTokenProvider(null)
  }, [getAccessTokenSilently, isAuthenticated])

  useEffect(() => {
    if (authLoading || !isAuthenticated) return
    const refreshTimer = window.setTimeout(() => { void refreshProfile() }, 0)
    return () => window.clearTimeout(refreshTimer)
  }, [authLoading, isAuthenticated, refreshProfile])

  const login = useCallback(() => loginWithRedirect(), [loginWithRedirect])
  const logout = useCallback(() => auth0Logout({
    logoutParams: { returnTo: window.location.origin },
  }), [auth0Logout])

  const hasCurrentProfile = isAuthenticated
    && Boolean(auth0User?.sub)
    && profileState.subject === auth0User.sub
  const currentUser = hasCurrentProfile ? profileState.user : null
  const profileError = hasCurrentProfile ? profileState.error : null

  const value = useMemo(() => ({
    isAuthenticated,
    loading: authLoading || (isAuthenticated && !hasCurrentProfile),
    currentUser,
    profileError,
    refreshProfile,
    login,
    logout,
  }), [isAuthenticated, authLoading, hasCurrentProfile, currentUser, profileError, refreshProfile, login, logout])

  return <AuthSessionContext.Provider value={value}>{children}</AuthSessionContext.Provider>
}
