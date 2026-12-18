import type { AppRouteId } from '../theme/settingsStore'

export type AppDestination =
  | { route: 'home' }
  | { route: 'analytics' }
  | { route: 'transactions'; editTxId?: number; category?: string }
  | { route: 'accounts' }
  | { route: 'account-detail'; targetType: 'account' | 'card'; targetId: string }
  | { route: 'account-audit'; targetType: 'account' | 'card'; targetId: string }
  | { route: 'budgets' }
  | { route: 'shortcuts' }
  | { route: 'settings' }

/**
 * Returns top-level sidebar tab ID matching a destination.
 */
export function resolveActiveNavRoute(dest: AppDestination): AppRouteId {
  if (dest.route === 'account-detail' || dest.route === 'account-audit') return 'accounts'
  return dest.route
}

export function destinationForRoute(route: AppRouteId): AppDestination {
  switch (route) {
    case 'analytics':
      return { route: 'analytics' }
    case 'transactions':
      return { route: 'transactions' }
    case 'accounts':
      return { route: 'accounts' }
    case 'budgets':
      return { route: 'budgets' }
    case 'shortcuts':
      return { route: 'shortcuts' }
    case 'settings':
      return { route: 'settings' }
    case 'home':
    default:
      return { route: 'home' }
  }
}

export function buildUrlForDestination(dest: AppDestination): string {
  switch (dest.route) {
    case 'home':
      return '/'
    case 'analytics':
      return '/analytics'
    case 'transactions': {
      const params = new URLSearchParams()
      if (dest.editTxId) params.set('edit', String(dest.editTxId))
      if (dest.category) params.set('category', dest.category)
      const qs = params.toString()
      return qs ? `/transactions?${qs}` : '/transactions'
    }
    case 'accounts':
      return '/accounts'
    case 'account-detail':
      return dest.targetType === 'card'
        ? `/cards/${encodeURIComponent(dest.targetId)}`
        : `/accounts/${encodeURIComponent(dest.targetId)}`
    case 'account-audit':
      return dest.targetType === 'card'
        ? `/cards/${encodeURIComponent(dest.targetId)}/audit`
        : `/accounts/${encodeURIComponent(dest.targetId)}/audit`
    case 'budgets':
      return '/budgets'
    case 'shortcuts':
      return '/shortcuts'
    case 'settings':
      return '/settings'
  }
}

export function parseLocationToDestination(
  pathname = typeof window !== 'undefined' ? window.location.pathname : '/',
  search = typeof window !== 'undefined' ? window.location.search : '',
): AppDestination {
  const clean = pathname.replace(/\/+$/, '') || '/'
  if (clean === '/' || clean === '/home') {
    return { route: 'home' }
  }
  if (clean === '/analytics' || clean === '/insights') {
    return { route: 'analytics' }
  }
  if (clean === '/transactions') {
    const params = new URLSearchParams(search)
    const editRaw = Number(params.get('edit'))
    const catRaw = params.get('category')?.trim() || undefined
    return {
      route: 'transactions',
      editTxId: Number.isFinite(editRaw) && editRaw > 0 ? editRaw : undefined,
      category: catRaw,
    }
  }
  if (clean === '/accounts') {
    return { route: 'accounts' }
  }
  if (clean.startsWith('/accounts/')) {
    const rest = clean.slice('/accounts/'.length)
    if (rest.endsWith('/audit')) {
      const id = decodeURIComponent(rest.slice(0, -'/audit'.length))
      if (id) return { route: 'account-audit', targetType: 'account', targetId: id }
    }
    const id = decodeURIComponent(rest)
    if (id) return { route: 'account-detail', targetType: 'account', targetId: id }
    return { route: 'accounts' }
  }
  if (clean.startsWith('/cards/')) {
    const rest = clean.slice('/cards/'.length)
    if (rest.endsWith('/audit')) {
      const id = decodeURIComponent(rest.slice(0, -'/audit'.length))
      if (id) return { route: 'account-audit', targetType: 'card', targetId: id }
    }
    const id = decodeURIComponent(rest)
    if (id) return { route: 'account-detail', targetType: 'card', targetId: id }
    return { route: 'accounts' }
  }
  if (clean === '/budgets') {
    return { route: 'budgets' }
  }
  if (clean === '/shortcuts') {
    return { route: 'shortcuts' }
  }
  if (clean === '/settings') {
    return { route: 'settings' }
  }
  return { route: 'home' }
}
