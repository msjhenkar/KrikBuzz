import { renderToStaticMarkup } from 'react-dom/server'
import { MemoryRouter } from 'react-router-dom'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { describe, expect, it, vi } from 'vitest'
import { useAuth } from '../context/AuthContext'
import { loginDestination } from '../utils/loginDestination'
import App from '../App'

vi.mock('../context/AuthContext', () => ({ useAuth: vi.fn() }))

function renderRoute(path, role) {
  useAuth.mockReturnValue({
    user: role ? { role, name: 'Mira' } : null,
    authModal: { open: false },
    isAuthenticated: Boolean(role),
    isAdmin: role === 'ADMIN',
  })
  return renderToStaticMarkup(
    <QueryClientProvider client={new QueryClient()}>
      <MemoryRouter initialEntries={[path]}><App /></MemoryRouter>
    </QueryClientProvider>
  )
}

describe('admin access', () => {
  it('routes each account to its home page', () => {
    expect(loginDestination({ role: 'ADMIN' })).toBe('/admin')
    expect(loginDestination({ role: 'FAN' })).toBe('/')
  })

  it('keeps visitors and fans out of the console', () => {
    expect(renderRoute('/admin')).toBe('')
    expect(renderRoute('/admin/scoring', 'FAN')).toBe('')
    expect(renderRoute('/admin/login')).toBe('')
  })

  it('renders shared login and signup forms', () => {
    expect(renderRoute('/signup')).toContain('Create a KrikBuzz account')
    expect(renderRoute('/login')).toContain('type="password"')
  })

  it('shows the separate dashboard to admins', () => {
    expect(renderRoute('/admin', 'ADMIN')).toContain('Operations Overview')
  })
})