export function loginDestination(user) {
  return user?.role === 'ADMIN' ? '/admin' : '/'
}